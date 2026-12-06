# Keycloak

## Table of Contents
> 📚 **Topic 17 of 18** in [Topics (learning path)](../README.md#topics-learning-path) · ← Previous: [OAuth2 & OpenID Connect](OAuth2.md) · Next: [Company Portal](Mini-Project-Company-Portal.md) →

1. [What is an Authentication Server?](#1-what-is-an-authentication-server)
2. [Understanding Keycloak](#2-understanding-keycloak)
3. [Understanding Keycloak Configuration](#3-understanding-keycloak-configuration)
4. [Understanding Single Sign-On (SSO)](#4-understanding-single-sign-on-sso)
5. [Understanding the Keycloak REST API](#5-understanding-the-keycloak-rest-api)
6. [Spring Boot OAuth2 Resource Server](#6-spring-boot-oauth2-resource-server)
7. [Understanding Server Configuration](#7-understanding-server-configuration)
8. [Keycloak in This Project](#8-keycloak-in-this-project)

> **Versions (verified):** Keycloak **26.8** (`quay.io/keycloak/keycloak`), Spring Boot 4.2 starter **`spring-boot-starter-security-oauth2-resource-server`** (the old name `spring-boot-starter-oauth2-resource-server` is deprecated in Boot 4).
> The old **Keycloak Spring Boot adapter** (`keycloak-spring-boot-starter`, `KeycloakWebSecurityConfigurerAdapter`) is **deprecated and removed**. Use standard **Spring Security OAuth2** instead.
>
> *(Resilience4j / @CircuitBreaker are covered in [Circuit-Breaker-Tracing.md](Circuit-Breaker-Tracing.md).)*

---

## 1. What is an Authentication Server?

### Authentication vs. Authorization
| | **Authentication** (AuthN) | **Authorization** (AuthZ) |
|---|---|---|
| Question | **Who are you?** | **What are you allowed to do?** |
| Example | Login with username + password, OTP, fingerprint | Only `ADMIN` can delete users |
| HTTP error | **401 Unauthorized** (not logged in / invalid token) | **403 Forbidden** (logged in, but no permission) |
| Happens | First | After authentication |

### The problem in microservices
In a monolith, one app checks the password and keeps a session. With many services:
- Each service implementing its own login is duplicated and insecure
- Users would log in to each service separately
- Passwords would be spread over many databases
- Sessions don't work well across stateless, scaled services

### The solution: a central Authentication Server
An **authentication server** (also **Identity Provider, IdP**, or **Authorization Server**) is a dedicated service that:
- **Authenticates users** (login page, MFA, social login)
- **Issues tokens** (access token, ID token, refresh token)
- **Manages users, roles and clients** in one place
- Lets other services **trust its tokens** instead of handling passwords

```
                 1. login (username/password)
  User/Browser ─────────────────────────────────► ┌──────────────────────┐
       │        ◄──────────────────────────────── │ Authentication Server│
       │          2. access token (JWT)           │ (Keycloak)           │
       │                                          └──────────┬───────────┘
       │ 3. GET /users                                       │ public keys (JWKS)
       │    Authorization: Bearer <JWT>                      │ fetched once, cached
       ▼                                                     ▼
  ┌──────────────┐    4. verify JWT signature with public key, check roles
  │ user-service │ ── no call to the auth server per request needed
  └──────────────┘
```

### Standards: OAuth 2.0, OpenID Connect, JWT

**OAuth 2.0**: a standard (RFC 6749) for **delegated authorization**: a client gets an **access token** to call an API on behalf of a user (or itself).

**OAuth 2.0 roles:**
| Role | Meaning | In our system |
|---|---|---|
| **Resource Owner** | The user who owns the data | Alice |
| **Client** | The application requesting access | Web/mobile app, Postman, api-gateway |
| **Authorization Server** | Authenticates and issues tokens | **Keycloak** |
| **Resource Server** | The API that accepts tokens | **user-service**, spring-microservice |

**OpenID Connect (OIDC)**: an **identity layer on top of OAuth 2.0**. OAuth 2.0 is about *access*; OIDC adds *authentication* (who the user is):
- **ID Token** (JWT with user identity: `sub`, `name`, `email`)
- `/userinfo` endpoint
- **Discovery** document `/.well-known/openid-configuration`
- Standard scopes: `openid`, `profile`, `email`

**Tokens:**
| Token | Purpose | Format | Lifetime |
|---|---|---|---|
| **Access token** | Sent to APIs: `Authorization: Bearer …` | JWT (in Keycloak) | Short (e.g., 5 min) |
| **ID token** | Tells the **client** who logged in (OIDC) | JWT | Short |
| **Refresh token** | Get a new access token without logging in again | Opaque/JWT | Longer (e.g., 30 min) |

**JWT (JSON Web Token)**: `header.payload.signature`, Base64URL-encoded:
```
eyJhbGciOiJSUzI1NiJ9 . eyJzdWIiOiI5YjEiLCJyZWFsbV9hY2Nlc3MiOnsi... . SflKxwRJSMeKKF2QT4fw...
└────── header ─────┘   └──────────────── payload (claims) ───────┘   └─── signature ───┘
```
Decoded payload (Keycloak access token):
```json
{
  "exp": 1765000000,
  "iat": 1764999700,
  "iss": "http://localhost:8180/realms/microservices",   // issuer = Keycloak realm
  "aud": "account",
  "sub": "9b1c2d3e-...",                                  // user ID
  "azp": "spring-microservice",                           // client that requested it
  "preferred_username": "alice",
  "email": "alice@mail.com",
  "realm_access": { "roles": ["USER", "offline_access"] },
  "resource_access": { "user-service": { "roles": ["ADMIN"] } },
  "scope": "openid profile email"
}
```
- **Signed** with Keycloak's **private key** (RS256); services verify it with the **public key** (from the JWKS endpoint), so nobody can forge or modify it
- **Not encrypted**: anyone can read it (decode at jwt.io), so never put secrets in it
- **Self-contained and stateless**: the resource server validates it locally (signature, `exp`, `iss`) without calling Keycloak

**OAuth 2.0 grant types (flows):**
| Grant type | Who uses it | Notes |
|---|---|---|
| **Authorization Code + PKCE** | Web apps, SPAs, mobile apps (users) | ✅ Recommended for user login; user logs in on the Keycloak page |
| **Client Credentials** | Service-to-service (no user) | ✅ Machine-to-machine (e.g., batch job → user-service) |
| **Refresh Token** | Any client | Renew access tokens |
| **Device Authorization** | TVs, CLIs | Login on another device |
| ~~Resource Owner Password~~ | – | ⚠️ Deprecated (OAuth 2.1). Only for testing (Keycloak: "Direct access grants") |
| ~~Implicit~~ | – | ❌ Deprecated |

**Authorization Code flow with PKCE:**
```
Browser/App          Keycloak                     user-service
    │ 1. redirect to /auth?client_id&code_challenge │
    │──────────────────►│                           │
    │ 2. login page, user enters password           │
    │◄─────────────────►│                           │
    │ 3. redirect back with ?code=abc               │
    │◄──────────────────│                           │
    │ 4. POST /token (code + code_verifier)         │
    │──────────────────►│                           │
    │ 5. access_token, id_token, refresh_token      │
    │◄──────────────────│                           │
    │ 6. GET /users  Authorization: Bearer <token>  │
    │──────────────────────────────────────────────►│ validate JWT
    │◄──────────────────────────────────────────────│ 200 OK
```

Popular authentication servers: **Keycloak**, Okta / Auth0, Microsoft Entra ID (Azure AD), AWS Cognito, Google Identity, **Spring Authorization Server** (build your own), Authentik, Zitadel.

---

## 2. Understanding Keycloak

**Keycloak** is an **open-source Identity and Access Management (IAM)** server. It provides login, user management and token issuing for your applications **with almost no code**.

- Created by **Red Hat** (JBoss community) in 2014; commercial version: Red Hat build of Keycloak
- **CNCF incubating project** (since 2023)
- Since version 17, runs on **Quarkus** (fast startup; old WildFly distribution retired); URLs no longer contain `/auth`
- Supports **OpenID Connect**, **OAuth 2.0**, **SAML 2.0**

**Features:**
| Feature | Description |
|---|---|
| **Single Sign-On (SSO) / Single Logout** | Log in once, access all apps |
| **Login pages** | Ready-made, themeable login, registration, forgot-password, account pages |
| **User management** | Users, groups, attributes, required actions (verify email, update password) |
| **Roles and permissions** | Realm roles, client roles, composite roles, groups; fine-grained authorization services |
| **Multi-factor authentication** | OTP (Google Authenticator), WebAuthn / passkeys |
| **Identity brokering / social login** | Login with Google, GitHub, Facebook, Microsoft, other OIDC/SAML IdPs |
| **User federation** | Connect existing **LDAP / Active Directory** users |
| **Admin console** | Web UI to manage everything |
| **REST APIs** | Admin REST API + OIDC endpoints |
| **Token customization** | Protocol mappers add claims (roles, attributes) to tokens |
| **Security features** | Brute-force detection, password policies, session management, token revocation |
| **Clustering** | High availability with Infinispan, database storage (PostgreSQL, MySQL, …) |

**Architecture: main concepts**
```
Keycloak server
├── Realm "master"              ← admin realm: manage Keycloak itself (don't use for apps)
└── Realm "microservices"       ← your realm (isolated tenant)
     ├── Clients                ← apps that use Keycloak
     │    ├── spring-microservice  (confidential: has a secret)
     │    ├── frontend-app         (public: SPA/mobile, PKCE)
     │    └── user-service         (bearer-only/resource server; client roles)
     ├── Users                  ← alice, bob (+ credentials, attributes)
     ├── Groups                 ← "admins", "employees"
     ├── Roles
     │    ├── Realm roles       ← USER, ADMIN (global within the realm)
     │    └── Client roles      ← user-service: users.read, users.write
     ├── Client scopes          ← profile, email, roles… (which claims go into tokens)
     ├── Identity providers     ← Google, GitHub
     ├── User federation        ← LDAP / AD
     ├── Authentication flows   ← browser login, MFA steps
     └── Sessions, Events, Keys, Themes, Realm settings
```

| Concept | Meaning |
|---|---|
| **Realm** | An isolated space with its own users, clients, roles and settings (like a tenant). Users of one realm can't log into another |
| **Client** | An application or service that requests authentication or tokens |
| **User** | A person (or service account) who can log in |
| **Role** | A permission label (`ADMIN`, `USER`) assigned to users/groups |
| **Group** | A set of users sharing roles and attributes |
| **Client scope** | A reusable set of claims/mappers included in tokens |
| **Protocol mapper** | Adds/transforms data in tokens (e.g., add `department` attribute) |
| **Session** | A logged-in user's state on the Keycloak server (enables SSO) |

---

## 3. Understanding Keycloak Configuration

### Running Keycloak with Docker
```powershell
docker run -d --name keycloak -p 8180:8080 `
  -e KC_BOOTSTRAP_ADMIN_USERNAME=admin `
  -e KC_BOOTSTRAP_ADMIN_PASSWORD=admin `
  quay.io/keycloak/keycloak:26.8 start-dev
```
- `start-dev`: development mode (HTTP, in-memory/H2 storage, caching off)
- Port **8180** on the host (to avoid clashing with your app on 8080)
- Admin console: **http://localhost:8180** → login `admin` / `admin`
- `KC_BOOTSTRAP_ADMIN_*` creates the first admin (older versions used `KEYCLOAK_ADMIN` / `KEYCLOAK_ADMIN_PASSWORD`)

Docker Compose:
```yaml
services:
  keycloak:
    image: quay.io/keycloak/keycloak:26.8
    container_name: keycloak
    command: start-dev --import-realm
    environment:
      KC_BOOTSTRAP_ADMIN_USERNAME: admin
      KC_BOOTSTRAP_ADMIN_PASSWORD: admin
      KC_HEALTH_ENABLED: "true"
    ports:
      - "8180:8080"
    volumes:
      - ./keycloak/realm-export.json:/opt/keycloak/data/import/realm-export.json   # auto-import realm
    networks: [backend]
```

### Step-by-step setup (Admin Console)

**1. Create a realm**
- Top-left dropdown (`master`) → **Create realm** → Name: `microservices` → Create

**2. Create realm roles**
- **Realm roles** → Create role → `USER`; again → `ADMIN`

**3. Create a user**
- **Users** → Add user → Username `alice`, Email `alice@mail.com`, First/Last name, **Email verified: On** → Create
- **Credentials** tab → Set password → `alice123`, **Temporary: Off**
- **Role mapping** tab → Assign role → `USER` (and `ADMIN` for an admin user)

**4. Create a client** (for an app that gets tokens)
- **Clients** → Create client
  - Client type: **OpenID Connect**
  - Client ID: `spring-microservice`
- Capability config:
  - **Client authentication: On** → *confidential* client (has a secret); Off → *public* client (SPA/mobile)
  - **Standard flow** ✅ (Authorization Code)
  - **Direct access grants** ✅ only for testing with username/password via Postman/curl
  - **Service accounts roles** ✅ if this client calls APIs as itself (Client Credentials)
- Login settings:
  - Valid redirect URIs: `http://localhost:8080/*`
  - Web origins: `http://localhost:8080` (CORS)
- Save → **Credentials** tab → copy the **Client secret**

**5. (Optional) Client roles**
- Clients → `user-service` → **Roles** → Create `users.read`, `users.write` → assign to users or groups

**6. (Optional) Groups**
- Groups → Create `admins` → Role mapping → `ADMIN` → add users to the group

**7. Check the token settings**
- **Realm settings → Tokens**: Access Token Lifespan (default 5 min), SSO Session Idle (30 min), SSO Session Max (10 h)
- **Realm settings → Keys**: RS256 signing key (public key used by services)
- **Realm settings → Login**: user registration, forgot password, remember me, email as username

### Client types
| Type | Secret | Used by | Flow |
|---|---|---|---|
| **Confidential** (client authentication ON) | ✅ | Server-side apps, API gateway, backend services | Authorization Code, Client Credentials |
| **Public** (client authentication OFF) | ❌ | SPAs (React/Angular), mobile apps | Authorization Code + **PKCE** |
| **Bearer-only** (concept) | – | APIs that only **validate** tokens (resource servers); in the new console simply a client with no flows enabled, often just to hold client roles | – |

### Realm roles vs. client roles
| | Realm roles | Client roles |
|---|---|---|
| Scope | Whole realm | One client (application) |
| Token claim | `realm_access.roles` | `resource_access.<client-id>.roles` |
| Example | `USER`, `ADMIN` | `user-service`: `users.read`, `users.write` |
| Use for | Global roles | App-specific permissions |

**Composite role**: a role containing other roles (e.g., `ADMIN` includes `USER`).

### Protocol mappers (custom claims)
Clients → `spring-microservice` → **Client scopes** → `spring-microservice-dedicated` → **Add mapper**:
- *User Attribute* → attribute `department` → token claim `department`
- *Group Membership* → claim `groups`
- *Audience* → add `user-service` to `aud` (so user-service can check the token is meant for it)

### Export / import a realm
Export from the console: Realm settings → Action (top-right) → **Partial export** (users not included). Full export with the CLI:
```powershell
docker exec keycloak /opt/keycloak/bin/kc.sh export --dir /tmp/export --realm microservices --users realm_file
docker cp keycloak:/tmp/export ./keycloak
```
Import on startup: put JSON files in `/opt/keycloak/data/import` and start with `--import-realm` (shown in the Compose file above). Version-control the realm JSON so everyone gets the same setup.

---

## 4. Understanding Single Sign-On (SSO)

**Single Sign-On** = log in **once** and access **many applications** without logging in again.

Everyday example: log into Gmail → open YouTube, Google Drive, Google Calendar → already logged in.

```
                         ┌──────────────────────────────┐
                         │     Keycloak (realm)         │
                         │  SSO session cookie for alice│
                         └────▲─────────▲──────────▲────┘
             1st: login page  │         │          │  2nd, 3rd: no login page
                              │         │          │  (session already exists)
                     ┌────────┴──┐ ┌────┴─────┐ ┌──┴─────────┐
                     │ Shop App  │ │ Admin App│ │ Report App │
                     └───────────┘ └──────────┘ └────────────┘
```

**How SSO works with Keycloak (OIDC):**
1. Alice opens **Shop App** → not logged in → redirected to Keycloak login page
2. She logs in → Keycloak creates an **SSO session** and sets a **session cookie** on its own domain (`KEYCLOAK_SESSION`, `KEYCLOAK_IDENTITY`)
3. Keycloak redirects back to Shop App with an authorization code → Shop App gets tokens
4. Alice opens **Admin App** → redirected to Keycloak → Keycloak **sees the session cookie** → **no login page**, redirects back immediately with a code
5. Admin App gets its own tokens; Alice is logged in without typing a password again

```
Admin App ──redirect──► Keycloak: "session cookie present? ✅" ──redirect + code──► Admin App
```

**Single Logout (SLO):** logging out of one app ends the Keycloak SSO session, and Keycloak notifies the other clients (front-channel / back-channel logout).
```
GET http://localhost:8180/realms/microservices/protocol/openid-connect/logout
    ?post_logout_redirect_uri=http://localhost:8080&id_token_hint=<id_token>
```

**Benefits of SSO:**
| Benefit | Explanation |
|---|---|
| Better user experience | One login, fewer passwords to remember |
| Better security | Passwords only entered on one trusted page; central MFA and password policies |
| Central control | Disable a user once → access to all apps revoked |
| Less development | Apps don't build login/registration/reset-password |
| Auditing | All logins in one place (Keycloak Events) |

**Risks:** the IdP is a single point of failure (run it highly available), and a stolen session gives access to all apps (use MFA and short sessions).

**Related:** **Identity brokering**: Keycloak can delegate login to Google/GitHub/Microsoft ("Login with Google") and still issue its own tokens. **SAML 2.0** SSO is also supported for enterprise apps.

---

## 5. Understanding the Keycloak REST API

Keycloak exposes two kinds of APIs:

| API | Base path | Purpose |
|---|---|---|
| **OpenID Connect endpoints** | `/realms/{realm}/protocol/openid-connect/...` | Get/refresh/validate/revoke tokens, user info, logout (used by apps) |
| **Admin REST API** | `/admin/realms/{realm}/...` | Manage realms, users, roles, clients, groups programmatically (used by admin tools/backends) |

Base URL below: `http://localhost:8180`, realm `microservices`.

### OIDC discovery
```
GET /realms/microservices/.well-known/openid-configuration
```
Returns all endpoint URLs:
```json
{
  "issuer": "http://localhost:8180/realms/microservices",
  "authorization_endpoint": ".../protocol/openid-connect/auth",
  "token_endpoint": ".../protocol/openid-connect/token",
  "userinfo_endpoint": ".../protocol/openid-connect/userinfo",
  "end_session_endpoint": ".../protocol/openid-connect/logout",
  "jwks_uri": ".../protocol/openid-connect/certs",
  "introspection_endpoint": ".../protocol/openid-connect/token/introspect",
  "grant_types_supported": ["authorization_code", "client_credentials", "refresh_token", "password", ...]
}
```

### OIDC endpoints
| Endpoint | Method | Purpose |
|---|---|---|
| `/protocol/openid-connect/auth` | GET | Login page (start Authorization Code flow) |
| `/protocol/openid-connect/token` | POST | Get tokens (code, client credentials, password, refresh) |
| `/protocol/openid-connect/userinfo` | GET | User info for an access token |
| `/protocol/openid-connect/certs` | GET | **JWKS**: public keys to verify JWT signatures |
| `/protocol/openid-connect/token/introspect` | POST | Check if a token is active (for opaque tokens) |
| `/protocol/openid-connect/revoke` | POST | Revoke a token |
| `/protocol/openid-connect/logout` | GET/POST | End the SSO session |

**Get a token: Password grant** (testing only; needs "Direct access grants" enabled):
```powershell
$token = Invoke-RestMethod -Method Post `
  -Uri http://localhost:8180/realms/microservices/protocol/openid-connect/token `
  -ContentType 'application/x-www-form-urlencoded' `
  -Body @{
    grant_type    = 'password'
    client_id     = 'spring-microservice'
    client_secret = '<client-secret>'
    username      = 'alice'
    password      = 'alice123'
    scope         = 'openid'
  }
$token.access_token
```
Response:
```json
{
  "access_token": "eyJhbGciOiJSUzI1NiIs...",
  "expires_in": 300,
  "refresh_expires_in": 1800,
  "refresh_token": "eyJhbGciOiJIUzUxMiIs...",
  "token_type": "Bearer",
  "id_token": "eyJhbGciOiJSUzI1NiIs...",
  "scope": "openid profile email"
}
```

**Client Credentials** (service-to-service; needs "Service accounts roles" enabled):
```powershell
Invoke-RestMethod -Method Post -Uri http://localhost:8180/realms/microservices/protocol/openid-connect/token `
  -Body @{ grant_type='client_credentials'; client_id='spring-microservice'; client_secret='<client-secret>' }
```

**Refresh a token:**
```powershell
Invoke-RestMethod -Method Post -Uri http://localhost:8180/realms/microservices/protocol/openid-connect/token `
  -Body @{ grant_type='refresh_token'; client_id='spring-microservice'; client_secret='<secret>'; refresh_token=$token.refresh_token }
```

**User info:**
```powershell
Invoke-RestMethod http://localhost:8180/realms/microservices/protocol/openid-connect/userinfo `
  -Headers @{ Authorization = "Bearer $($token.access_token)" }
```

**Call your API with the token:**
```powershell
Invoke-RestMethod http://localhost:8081/users -Headers @{ Authorization = "Bearer $($token.access_token)" }
```

### Admin REST API
**1. Get an admin token** (from the `master` realm with the built-in `admin-cli` client):
```powershell
$admin = Invoke-RestMethod -Method Post `
  -Uri http://localhost:8180/realms/master/protocol/openid-connect/token `
  -Body @{ grant_type='password'; client_id='admin-cli'; username='admin'; password='admin' }
$h = @{ Authorization = "Bearer $($admin.access_token)" }
```
In production, use a **confidential client with a service account** in your realm, given only the needed `realm-management` roles (e.g., `manage-users`, `view-users`), instead of the master admin.

**2. Call admin endpoints:**
| Operation | Method & path |
|---|---|
| List users | `GET /admin/realms/{realm}/users?search=ali&first=0&max=20` |
| Get user | `GET /admin/realms/{realm}/users/{id}` |
| Create user | `POST /admin/realms/{realm}/users` |
| Update user | `PUT /admin/realms/{realm}/users/{id}` |
| Delete user | `DELETE /admin/realms/{realm}/users/{id}` |
| Set password | `PUT /admin/realms/{realm}/users/{id}/reset-password` |
| List realm roles | `GET /admin/realms/{realm}/roles` |
| Assign realm roles | `POST /admin/realms/{realm}/users/{id}/role-mappings/realm` |
| User's roles | `GET /admin/realms/{realm}/users/{id}/role-mappings` |
| List clients | `GET /admin/realms/{realm}/clients` |
| List groups | `GET /admin/realms/{realm}/groups` |
| User sessions | `GET /admin/realms/{realm}/users/{id}/sessions` |
| Logout user | `POST /admin/realms/{realm}/users/{id}/logout` |

```powershell
# Create a user
Invoke-RestMethod -Method Post -Uri http://localhost:8180/admin/realms/microservices/users -Headers $h `
  -ContentType 'application/json' -Body (@{
    username = 'bob'; email = 'bob@mail.com'; enabled = $true; emailVerified = $true
    credentials = @(@{ type = 'password'; value = 'bob123'; temporary = $false })
  } | ConvertTo-Json -Depth 3)

# Find the user and assign the USER realm role
$bob  = (Invoke-RestMethod "http://localhost:8180/admin/realms/microservices/users?username=bob&exact=true" -Headers $h)[0]
$role = Invoke-RestMethod http://localhost:8180/admin/realms/microservices/roles/USER -Headers $h
Invoke-RestMethod -Method Post -Uri "http://localhost:8180/admin/realms/microservices/users/$($bob.id)/role-mappings/realm" `
  -Headers $h -ContentType 'application/json' -Body (ConvertTo-Json @($role) -Depth 3)
```
A `201 Created` response has a `Location` header with the new user's ID.

**From Java**: use the official admin client:
```gradle
implementation 'org.keycloak:keycloak-admin-client:<version matching your Keycloak>'
```
```java
Keycloak kc = KeycloakBuilder.builder()
        .serverUrl("http://localhost:8180")
        .realm("microservices")
        .grantType(OAuth2Constants.CLIENT_CREDENTIALS)
        .clientId("user-admin-client")
        .clientSecret("<secret>")
        .build();

UserRepresentation user = new UserRepresentation();
user.setUsername("carol");
user.setEnabled(true);
Response response = kc.realm("microservices").users().create(user);   // 201
List<UserRepresentation> users = kc.realm("microservices").users().search("car");
```
Typical use: a `user-service` "register" endpoint that creates the account in Keycloak.

---

## 6. Spring Boot OAuth2 Resource Server

A **resource server** is an API that **accepts and validates access tokens**. Spring Security's OAuth2 Resource Server support validates Keycloak JWTs automatically.

```
Request: GET /users   Authorization: Bearer eyJhbGci...
   │
   ▼
Spring Security filter chain
   ├─ BearerTokenAuthenticationFilter: extracts the token
   ├─ JwtDecoder: verifies signature (Keycloak public key from JWKS, cached),
   │             checks exp/nbf, issuer (iss)
   ├─ JwtAuthenticationConverter: JWT claims → Authentication + authorities (roles)
   └─ Authorization rules: hasRole("ADMIN")? → 403 if not
   │
   ▼
Controller (only if valid)          invalid/missing token → 401
```

### 1. Dependency
```gradle
dependencies {
    implementation 'org.springframework.boot:spring-boot-starter-web'
    implementation 'org.springframework.boot:spring-boot-starter-security-oauth2-resource-server'   // Spring Boot 4 name
    testImplementation 'org.springframework.security:spring-security-test'
}
```
| Spring Boot | Starter |
|---|---|
| 2.x / 3.x | `spring-boot-starter-oauth2-resource-server` |
| **4.x** | **`spring-boot-starter-security-oauth2-resource-server`** (old name deprecated) |

### 2. Configuration
```yaml
spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: http://localhost:8180/realms/microservices
          # optional: jwk-set-uri: http://localhost:8180/realms/microservices/protocol/openid-connect/certs
```
- **`issuer-uri`**: Spring reads the discovery document at startup, finds `jwks_uri`, and validates that the token's `iss` claim equals this value
- **`jwk-set-uri`**: use the keys directly (no discovery call at startup, but **no issuer check** unless you add it)

With just this, **every endpoint requires a valid token** (401 without one).

### 3. Security configuration and role mapping
Keycloak puts roles in **`realm_access.roles`** and **`resource_access.<client>.roles`**, but Spring Security by default reads only the **`scope`** claim (`SCOPE_openid`, `SCOPE_profile`). You need a **converter** to map Keycloak roles to `ROLE_...` authorities.

```java
package com.lsb.user_servicce.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.util.*;
import java.util.stream.Stream;

@Configuration
@EnableMethodSecurity                       // enables @PreAuthorize
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())                                   // stateless REST API
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/", "/actuator/health").permitAll()       // public
                .requestMatchers(HttpMethod.GET, "/users/**").hasAnyRole("USER", "ADMIN")
                .requestMatchers(HttpMethod.POST, "/users/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/users/**").hasRole("ADMIN")
                .anyRequest().authenticated())
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> jwt.jwtAuthenticationConverter(keycloakJwtConverter())));
        return http.build();
    }

    /** Maps Keycloak realm roles + client roles → ROLE_xxx authorities, uses preferred_username as name. */
    private Converter<Jwt, AbstractAuthenticationToken> keycloakJwtConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setPrincipalClaimName("preferred_username");
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            Stream<String> realmRoles = extractRoles(jwt.getClaimAsMap("realm_access"));

            Map<String, Object> resourceAccess = jwt.getClaimAsMap("resource_access");
            Stream<String> clientRoles = resourceAccess == null ? Stream.empty()
                    : resourceAccess.values().stream()
                        .filter(Map.class::isInstance)
                        .flatMap(client -> extractRoles((Map<String, Object>) client));

            return Stream.concat(realmRoles, clientRoles)
                    .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                    .map(GrantedAuthority.class::cast)
                    .toList();
        });
        return converter;
    }

    @SuppressWarnings("unchecked")
    private static Stream<String> extractRoles(Map<String, Object> claim) {
        if (claim == null || !(claim.get("roles") instanceof Collection<?> roles)) return Stream.empty();
        return roles.stream().map(String::valueOf);
    }
}
```
Keycloak role `ADMIN` → authority `ROLE_ADMIN` → `hasRole("ADMIN")` ✅

### 4. Method-level security and reading the token
```java
@RestController
@RequestMapping("/users")
public class UserController {

    @GetMapping
    @PreAuthorize("hasAnyRole('USER','ADMIN')")
    public List<UserResponse> findAll() { ... }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public void delete(@PathVariable Long id) { ... }

    @GetMapping("/me")
    public Map<String, Object> me(@AuthenticationPrincipal Jwt jwt) {
        return Map.of(
            "id", jwt.getSubject(),
            "username", jwt.getClaimAsString("preferred_username"),
            "email", jwt.getClaimAsString("email"),
            "roles", jwt.getClaimAsMap("realm_access").get("roles"));
    }

    @GetMapping("/whoami")
    public String whoami(Authentication auth) {
        return auth.getName() + " " + auth.getAuthorities();   // alice [ROLE_USER, ...]
    }
}
```

### 5. Responses
| Situation | Status |
|---|---|
| No `Authorization` header | **401** + `WWW-Authenticate: Bearer` |
| Invalid signature / expired / wrong issuer | **401** + `WWW-Authenticate: Bearer error="invalid_token"` |
| Valid token, missing role | **403 Forbidden** |
| Valid token + role | 200 |

### 6. Audience validation (recommended)
Make sure tokens were issued **for this service** (add an *Audience* mapper in Keycloak so `aud` contains `user-service`):
```yaml
spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: http://localhost:8180/realms/microservices
          audiences: user-service
```

### 7. Propagating the token to other services
When `spring-microservice` calls `user-service`, forward the user's token:
```java
@Bean
RestClient userServiceClient(RestClient.Builder builder) {
    return builder
        .baseUrl("http://user-service:8081")
        .requestInterceptor((request, body, execution) -> {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth instanceof JwtAuthenticationToken jwtAuth) {
                request.getHeaders().setBearerAuth(jwtAuth.getToken().getTokenValue());
            }
            return execution.execute(request, body);
        })
        .build();
}
```
For calls **without a user** (scheduled jobs), use the **Client Credentials** grant with `spring-boot-starter-security-oauth2-client` (`OAuth2ClientHttpRequestInterceptor`).

### 8. Testing secured endpoints
`spring-security-test` lets you fake a JWT, so no Keycloak is needed in tests:
```java
@WebMvcTest(UserController.class)
@Import(SecurityConfig.class)
class UserControllerSecurityTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean JwtDecoder jwtDecoder;              // avoid contacting Keycloak

    @Test
    void noToken_returns401() throws Exception {
        mockMvc.perform(get("/users")).andExpect(status().isUnauthorized());
    }

    @Test
    void userRole_canRead() throws Exception {
        mockMvc.perform(get("/users").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
               .andExpect(status().isOk());
    }

    @Test
    void userRole_cannotDelete() throws Exception {
        mockMvc.perform(delete("/users/1").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
               .andExpect(status().isForbidden());
    }
}
```
(`import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;`)

---

## 7. Understanding Server Configuration

### Keycloak server configuration
Keycloak is configured by **CLI options**, **environment variables** (`KC_` prefix) or `conf/keycloak.conf`:
```
--db=postgres          ⇔   KC_DB=postgres          ⇔   db=postgres  (keycloak.conf)
```

| Option (env var) | Purpose |
|---|---|
| `start-dev` / `start` | Development mode / **production mode** (requires HTTPS + hostname) |
| `KC_BOOTSTRAP_ADMIN_USERNAME` / `_PASSWORD` | Initial admin user |
| `KC_DB` | Database vendor: `postgres`, `mysql`, `mariadb`, `mssql`, `oracle` (`dev-file` in dev mode) |
| `KC_DB_URL`, `KC_DB_USERNAME`, `KC_DB_PASSWORD` | Database connection |
| `KC_HOSTNAME` | Public URL of Keycloak (e.g., `https://auth.example.com`): used in the token `iss` and redirects |
| `KC_HTTP_ENABLED` | Allow plain HTTP (e.g., behind a TLS-terminating proxy) |
| `KC_HTTPS_CERTIFICATE_FILE` / `_KEY_FILE` | TLS certificate |
| `KC_PROXY_HEADERS` | `xforwarded` / `forwarded` when behind a reverse proxy |
| `KC_HEALTH_ENABLED` | `/health/ready`, `/health/live` (on management port **9000**) |
| `KC_METRICS_ENABLED` | Prometheus metrics at `/metrics` (port 9000) |
| `KC_LOG_LEVEL` | Logging, e.g., `INFO,org.keycloak:debug` |
| `--import-realm` | Import realm JSON from `/opt/keycloak/data/import` at startup |

**Production-like Docker Compose** (Keycloak + PostgreSQL):
```yaml
services:
  keycloak-db:
    image: postgres:17
    environment:
      POSTGRES_DB: keycloak
      POSTGRES_USER: keycloak
      POSTGRES_PASSWORD: keycloak
    volumes:
      - keycloak-db-data:/var/lib/postgresql/data
    networks: [backend]

  keycloak:
    image: quay.io/keycloak/keycloak:26.8
    command: start --import-realm
    environment:
      KC_DB: postgres
      KC_DB_URL: jdbc:postgresql://keycloak-db:5432/keycloak
      KC_DB_USERNAME: keycloak
      KC_DB_PASSWORD: keycloak
      KC_HOSTNAME: http://localhost:8180
      KC_HTTP_ENABLED: "true"            # only behind TLS proxy / for local testing
      KC_HEALTH_ENABLED: "true"
      KC_BOOTSTRAP_ADMIN_USERNAME: admin
      KC_BOOTSTRAP_ADMIN_PASSWORD: admin
    ports:
      - "8180:8080"
    depends_on: [keycloak-db]
    volumes:
      - ./keycloak:/opt/keycloak/data/import
    networks: [backend]

volumes:
  keycloak-db-data:
```

### The Docker issuer problem ⚠️
Tokens contain `iss` = the URL **the client used to reach Keycloak**:
- Postman/browser on your PC uses `http://localhost:8180` → `iss: http://localhost:8180/realms/microservices`
- `user-service` **inside Docker** can't reach `localhost:8180` (that's its own container); it must use `http://keycloak:8080`
- If the service uses `issuer-uri: http://keycloak:8080/realms/microservices`, the issuer **doesn't match** → **401 invalid_token**

Solutions:
| Option | How |
|---|---|
| **1. Fixed hostname** (recommended) | `KC_HOSTNAME=http://localhost:8180` → tokens always have the `localhost:8180` issuer. In the service, set `issuer-uri: http://localhost:8180/realms/microservices` **for issuer validation** and `jwk-set-uri: http://keycloak:8080/realms/microservices/protocol/openid-connect/certs` **to fetch keys** (when both are set, Spring uses the JWK URI for keys and still validates `iss`) |
| 2. Same name everywhere | Add `127.0.0.1 keycloak` to your PC's hosts file and use `http://keycloak:8180`… for everything |
| 3. Get tokens via the gateway | All clients reach Keycloak through the same public URL |

```yaml
# user-service inside Docker
spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: ${KEYCLOAK_ISSUER:http://localhost:8180/realms/microservices}
          jwk-set-uri: ${KEYCLOAK_JWKS:http://localhost:8180/realms/microservices/protocol/openid-connect/certs}
```
```yaml
# docker-compose.yml
  user-service:
    environment:
      KEYCLOAK_ISSUER: http://localhost:8180/realms/microservices
      KEYCLOAK_JWKS: http://keycloak:8080/realms/microservices/protocol/openid-connect/certs
```

### Spring Boot server configuration for a secured microservice
`application.yml` (resource server):
```yaml
server:
  port: 8081
  forward-headers-strategy: framework     # behind gateway/proxy: respect X-Forwarded-*

spring:
  application:
    name: user-service
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: ${KEYCLOAK_ISSUER:http://localhost:8180/realms/microservices}
          jwk-set-uri: ${KEYCLOAK_JWKS:http://localhost:8180/realms/microservices/protocol/openid-connect/certs}
          audiences: user-service

logging:
  level:
    org.springframework.security: DEBUG   # while learning: see why a request is 401/403
```

### Securing the API Gateway
Two common designs:

**A. Gateway as resource server** (validate JWT at the edge, services validate too):
```yaml
spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: http://localhost:8180/realms/microservices
```
Spring Cloud Gateway (WebFlux) uses `ServerHttpSecurity` with `.oauth2ResourceServer(o -> o.jwt(...))`. The `Authorization` header is forwarded to services automatically.

**B. Gateway as OAuth2 client (BFF, Backend-for-Frontend)**: the gateway performs the login (Authorization Code), keeps tokens in its session, and adds them to downstream requests with the **`TokenRelay`** filter:
```yaml
spring:
  security:
    oauth2:
      client:
        provider:
          keycloak:
            issuer-uri: http://localhost:8180/realms/microservices
        registration:
          keycloak:
            provider: keycloak
            client-id: api-gateway
            client-secret: ${GATEWAY_CLIENT_SECRET}
            authorization-grant-type: authorization_code
            scope: openid,profile,email
  cloud:
    gateway:
      server:
        webflux:
          default-filters:
            - TokenRelay=
```
Browser never sees the tokens; good for SPAs.

**Defense in depth:** even behind the gateway, each service should **validate the JWT itself** (zero trust). Don't rely only on the network.

### Security checklist
- ✅ Use **HTTPS** in production (Keycloak in `start` mode requires it)
- ✅ Short access-token lifetime (5–15 min) + refresh tokens
- ✅ Validate **issuer**, **expiry** and **audience**
- ✅ Keep client secrets out of Git (env vars / secrets manager)
- ✅ Don't use the `master` realm for apps; don't use the master admin in code
- ✅ Disable "Direct access grants" (password grant) in production
- ✅ Enable brute-force detection, password policy, MFA for admins
- ✅ Persist Keycloak data in a real database (not dev-file) and back it up

---

## 8. Keycloak in This Project

Target architecture:
```
             ┌───────────────────────┐
             │ Keycloak :8180        │  realm "microservices"
             │ users: alice (USER),  │  client "spring-microservice"
             │        admin (ADMIN)  │
             └──────────┬────────────┘
       1. get token     │  JWKS (public keys)
   (Postman/browser)    │
                        ▼
Client ──Bearer JWT──► spring-microservice :8080 ──Bearer JWT (relayed)──► user-service :8081
                       (resource server,                                  (resource server,
                        validates JWT)                                     validates JWT + roles)
```

| Step | Change |
|---|---|
| 1 | `docker-compose.yml`: add `keycloak` (26.8, port 8180, `KC_HOSTNAME=http://localhost:8180`, realm import) |
| 2 | Create realm `microservices`, roles `USER`/`ADMIN`, users, client `spring-microservice`; export to `keycloak/realm-export.json` |
| 3 | Both services: add `spring-boot-starter-security-oauth2-resource-server`; configure `issuer-uri` + `jwk-set-uri` |
| 4 | Add `SecurityConfig` with the Keycloak role converter; protect `/users/**` |
| 5 | `spring-microservice`: forward the bearer token when calling `user-service` |
| 6 | Test: no token → 401; `alice` token → 200 on GET; DELETE → 403; admin → 200 |

Like Resilience4j and Zipkin, this needs **no Spring Cloud BOM**: it works directly with Spring Boot 4.2.

See also: [API-Gateway.md](API-Gateway.md) · [Circuit-Breaker-Tracing.md](Circuit-Breaker-Tracing.md) · [Spring-Boot-Testing.md](Spring-Boot-Testing.md) · [Docker-Compose.md](Docker-Compose.md)
