# Organization import (data migration)

`import_org.py` loads an organization chart (departments, employees, managers, approval lines) into the
portal **through the normal HR_ADMIN endpoints**, so after the import every value is ordinary data HR can
change in the portal: nothing is hard-coded.

- **Departments** are matched by `department_code`, **employees** by e-mail. Running the import again
  updates people instead of duplicating them. Fields the CSV doesn't have (Keycloak link, hire date, phone, …)
  are kept.
- **manager1** becomes the employee's manager. **manager1 / manager2** become approval levels 1 and 2 for
  every request type (`--no-lines` skips this).
- Without `--apply` the script only prints what it would do.

```bash
python tools/org-import/import_org.py tools/org-import/data/<file>.csv --email-domain <domain>          # dry run
python tools/org-import/import_org.py tools/org-import/data/<file>.csv --email-domain <domain> --apply  # write
```

The CSV format is described at the top of `import_org.py`.

**Personal data:** put real files in `tools/org-import/data/`. That folder is in `.gitignore`: never commit it.
