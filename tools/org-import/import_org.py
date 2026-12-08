"""Import an organization chart (CSV) into Company Portal through the gateway, as an HR_ADMIN user.

Everything goes through the normal HR endpoints, so every imported value stays data HR can change later:
  departments      POST/PUT /api/departments             (matched by code)
  employees        POST/PUT /api/employees               (matched by e-mail; existing fields not in the CSV are kept)
  managers         PUT      /api/employees/{id}          (column manager1)
  approval lines   PUT      /api/approvals/lines/{id}    (manager1, manager2 as levels 1-2, for every request type)

Running it again updates instead of duplicating. Without --apply it only prints what it would do.

CSV columns (UTF-8, header row):
  key, first_name, last_name, email_local, department_code, department_name, department_description,
  job_title, contract_type, manager1, manager2, remark
"key" is how the chart names the person; manager1/manager2 hold the key of another row.
"email_local" + "@" + --email-domain is the e-mail when the CSV has no "email" column.

Example:
  python tools/org-import/import_org.py tools/org-import/data/org.csv --email-domain example.com --apply
The HR password is read from ORG_IMPORT_PASSWORD (default: the user name, as in the dev realm).
"""
import argparse
import csv
import json
import os
import sys
import urllib.error
import urllib.parse
import urllib.request

KEEP = ("keycloakId", "hireDate", "phone", "gender", "dateOfBirth", "localName", "education", "workType",
        "contractStart", "contractEnd")


class Api:
    def __init__(self, gateway, token, apply):
        self.gateway, self.token, self.apply = gateway.rstrip("/"), token, apply

    def call(self, method, path, body=None):
        if method != "GET" and not self.apply:
            return 0, body
        data = json.dumps(body).encode() if body is not None else None
        req = urllib.request.Request(self.gateway + path, data=data, method=method)
        req.add_header("Authorization", "Bearer " + self.token)
        if data is not None:
            req.add_header("Content-Type", "application/json")
        try:
            with urllib.request.urlopen(req, timeout=30) as r:
                raw = r.read()
                return r.status, (json.loads(raw) if raw else None)
        except urllib.error.HTTPError as e:
            raw = e.read().decode(errors="replace")
            try:
                return e.code, json.loads(raw)
            except ValueError:
                return e.code, raw

    def must(self, method, path, body=None):
        status, answer = self.call(method, path, body)
        if status >= 300:
            raise SystemExit(f"{method} {path} -> {status}: {answer}")
        return answer


def token(keycloak, client, user, password):
    data = urllib.parse.urlencode({"grant_type": "password", "client_id": client,
                                   "username": user, "password": password}).encode()
    with urllib.request.urlopen(keycloak, data, timeout=30) as r:
        return json.load(r)["access_token"]


def all_employees(api):
    found, page = [], 0
    while True:
        body = api.must("GET", f"/api/employees?size=200&page={page}")
        found += body["content"]
        info = body.get("page", {})
        if page + 1 >= info.get("totalPages", 1):
            return found
        page += 1


def request_of(current, **changes):
    """The full EmployeeRequest: what the employee has now, with the CSV values on top."""
    base = {k: current.get(k) for k in ("firstName", "lastName", "email", "jobTitle", "departmentId", "managerId",
                                        "contractType", "remark") + KEEP} if current else {}
    base.update(changes)
    return base


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("csv")
    ap.add_argument("--email-domain", default="company.local", help="for rows without an e-mail (placeholder)")
    ap.add_argument("--gateway", default="http://localhost:8080")
    ap.add_argument("--keycloak", default="http://localhost:8180/realms/company/protocol/openid-connect/token")
    ap.add_argument("--client", default="portal-dev")
    ap.add_argument("--user", default="hana", help="an HR_ADMIN user")
    ap.add_argument("--no-lines", action="store_true", help="don't set approval lines")
    ap.add_argument("--apply", action="store_true", help="write; without it, only print the plan")
    args = ap.parse_args()

    rows = list(csv.DictReader(open(args.csv, encoding="utf-8-sig")))
    for r in rows:
        r["email"] = (r.get("email") or f"{r['email_local']}@{args.email_domain}").lower()
    keys = {r["key"] for r in rows}
    missing = {m for r in rows for m in (r["manager1"], r["manager2"]) if m and m not in keys}
    if missing:
        raise SystemExit(f"managers not in the file: {sorted(missing)}")

    api = Api(args.gateway, token(args.keycloak, args.client, args.user,
                                  os.environ.get("ORG_IMPORT_PASSWORD", args.user)), args.apply)
    print("APPLY" if args.apply else "DRY RUN (add --apply to write)")

    # ---- departments, by code ----
    depts = {d["code"]: d for d in api.must("GET", "/api/departments")}
    dept_id, made, changed = {}, 0, 0
    for r in rows:
        code = r["department_code"]
        if code in dept_id:
            continue
        want = {"code": code, "name": r["department_name"], "description": r["department_description"] or None}
        have = depts.get(code)
        if have is None:
            d = api.must("POST", "/api/departments", want)
            made += 1
            dept_id[code] = d.get("id") if args.apply else f"<new {code}>"
        else:
            if (have["name"], have.get("description")) != (want["name"], want["description"]):
                api.must("PUT", f"/api/departments/{have['id']}", want)
                changed += 1
            dept_id[code] = have["id"]
    print(f"departments: {made} new, {changed} updated, {len(dept_id) - made - changed} unchanged")

    # ---- employees, by e-mail (managers in a second pass: they may come later in the file) ----
    by_email = {e["email"].lower(): e for e in all_employees(api)}
    emp_id, made, changed = {}, 0, 0
    for r in rows:
        have = by_email.get(r["email"])
        fields = dict(firstName=r["first_name"], lastName=r["last_name"], email=r["email"],
                      jobTitle=r["job_title"] or None, departmentId=dept_id[r["department_code"]],
                      contractType=r["contract_type"] or None, remark=r["remark"] or None)
        if have is None:
            e = api.must("POST", "/api/employees", request_of(None, managerId=None, **fields))
            made += 1
            emp_id[r["key"]] = e["id"] if args.apply else f"<new {r['email']}>"
        else:
            body = request_of(have, **fields)
            if any(body[k] != have.get(k) for k in fields):
                have = api.must("PUT", f"/api/employees/{have['id']}", body) if args.apply else have
                changed += 1
            emp_id[r["key"]] = have["id"]
            by_email[r["email"]] = have
    print(f"employees: {made} new, {changed} updated, {len(rows) - made - changed} unchanged")

    if not args.apply:
        print("managers and approval lines: set after the employees exist (run with --apply)")
        return

    by_id = {e["id"]: e for e in all_employees(api)}
    changed = 0
    for r in rows:
        me = by_id[emp_id[r["key"]]]
        manager = emp_id.get(r["manager1"]) if r["manager1"] and r["manager1"] != r["key"] else None
        if me.get("managerId") != manager:
            api.must("PUT", f"/api/employees/{me['id']}", request_of(me, managerId=manager))
            changed += 1
    print(f"managers: {changed} set")

    if args.no_lines:
        return
    changed = 0
    for r in rows:
        me = emp_id[r["key"]]
        steps = []
        for m in (r["manager1"], r["manager2"]):
            who = emp_id.get(m) if m else None
            if who and who != me and who not in [s["approverId"] for s in steps]:
                steps.append({"level": len(steps) + 1, "approverId": who})
        if steps:
            api.must("PUT", f"/api/approvals/lines/{me}", {"approvers": steps})
            changed += 1
    print(f"approval lines: {changed} set (for every request type; HR can change any of them later)")


if __name__ == "__main__":
    sys.exit(main())
