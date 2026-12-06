# OAuth2 & OpenID Connect

## Table of Contents
> 📚 **Topic 16 of 18** in [Topics (learning path)](../README.md#topics-learning-path) · ← Previous: [Apache Kafka](Kafka.md) · Next: [Keycloak](Keycloak.md) →

1. [Understand OAuth2](#1-understand-oauth2)
   - [The problem OAuth2 solves](#the-problem-oauth2-solves)
   - [The four roles](#the-four-roles)
   - [Tokens](#tokens)
   - [Scopes](#scopes)
   - [Clients: confidential vs. public](#clients-confidential-vs-public)
   - [Grant types (flows)](#grant-types-flows)
   - [Endpoints](#endpoints)
2. [Understand OpenID Connect](#2-understand-openid-connect)
   - [Authentication vs. authorization](#authentication-vs-authorization)
   - [What OIDC adds](#what-oidc-adds)
   - [The ID Token](#the-id-token)
   - [Discovery and JWKS](#discovery-and-jwks)
3. [Understand the Abstract Protocol Flow](#3-understand-the-abstract-protocol-flow)
   - [The abstract flow (RFC 6749 §1.2)](#the-abstract-flow-rfc-6749-12)
   - [Concrete example: Authorization Code + PKCE](#concrete-example-authorization-code--pkce)
   - [Client Credentials (service to service)](#client-credentials-service-to-service)
   - [Refresh Token flow](#refresh-token-flow)
4. [OAuth2 in Spring Boot and This Project](#4-oauth2-in-spring-boot-and-this-project)

> **Specs:**
> - **OAuth 2.0** is defined in RFC 6749, and how to send bearer tokens is in RFC 6750.
> - **PKCE** is RFC 7636.
> - **OAuth 2.0 Security Best Current Practice** (RFC 9700, Jan 2025) is the current security guidance.
> - **OAuth 2.1** is still an IETF draft. It combines the above: PKCE is required, and Implicit and Password grants are removed.
> - **OpenID Connect Core 1.0** is published by the OpenID Foundation.
>
> **Spring Boot 4.2 starters:**
> - `spring-boot-starter-security-oauth2-client`
> - `spring-boot-starter-security-oauth2-resource-server`
> - `spring-boot-starter-security-oauth2-authorization-server`
>
> The old names `spring-boot-starter-oauth2-*` are deprecated.

---

## 1. Understand OAuth2

**OAuth 2.0** is an **authorization framework**. It lets an application get **limited access** to a user's resources on another service, **without ever seeing the user's password**. The app is given an **access token** instead.

> OAuth2 is about **authorization** ("what is this app allowed to do?"), **not authentication** ("who is the user?"). For identity, see OpenID Connect in §2.

### The problem OAuth2 solves

**Before OAuth (the password anti-pattern):**
```
User ──gives Gmail password──► PhotoPrintApp ──logs in as user──► Gmail
                                ❌ app has FULL access to everything
                                ❌ can't revoke the app without changing the password
                                ❌ app stores the password, so a leak exposes it
```

**With OAuth2 (delegated authorization):**
```
User ──"allow PhotoPrintApp to READ my photos"──► Google (Authorization Server)
Google ──access token (scope: photos.read, expires in 1h)──► PhotoPrintApp
PhotoPrintApp ──token──► Google Photos API   ✅ limited, ✅ expires, ✅ can be revoked, ✅ no password shared
```

**Analogy: a hotel key card.** At reception (the authorization server) you show your ID (log in) and get a **key card** (the access token). The card opens **only your room and the gym** (scopes), **expires at checkout** (expiry), and can be **cancelled** (revocation). The door lock (the resource server) only checks the card. It doesn't need to know who you are.

### The four roles

| Role | Who | Example | In microservices |
|---|---|---|---|
| **Resource Owner** | The **user** who owns the data and can grant access | You | End user |
| **Client** | The **application** that wants access, acting on the user's behalf or for itself | PhotoPrintApp, a React SPA, a mobile app | Frontend, API Gateway, or a service calling another service |
| **Authorization Server (AS)** | **Logs in** the user, asks for consent, and **issues tokens** | Google, GitHub, **Keycloak**, Okta, Auth0, Microsoft Entra ID | **Keycloak** |
| **Resource Server (RS)** | The **API** that holds protected data and **checks tokens** | Google Photos API | `user-service`, `order-service`… |

```
             ┌──────────────────┐
             │  Resource Owner  │  (user)
             └────────┬─────────┘
                      │ grants permission
┌──────────┐          ▼             ┌───────────────────────┐
│  Client  │◄────── tokens ─────────│ Authorization Server  │  (Keycloak)
│  (app)   │                        └───────────────────────┘
└────┬─────┘
     │ Authorization: Bearer <access token>
     ▼
┌──────────────────┐
│ Resource Server  │  (user-service API)
└──────────────────┘
```

### Tokens

| Token | Purpose | Lifetime | Who reads it |
|---|---|---|---|
| **Access Token** | Proves the client may call an API with certain scopes | **Short** (5–60 min) | **Resource server** |
| **Refresh Token** | Gets new access tokens without asking the user to log in again | **Long** (hours to days), can be rotated | **Authorization server** only |
| **ID Token** (OIDC) | Tells the client **who logged in** | Short | **Client** only, never sent to APIs |
| Authorization Code | A one-time code that is swapped for tokens | Very short (≤ 1 min), single use | Authorization server |

**Two formats for access tokens:**
| | **JWT (self-contained)** | **Opaque (reference)** |
|---|---|---|
| Looks like | `eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOi…` (header.payload.signature) | Random string `8xLOxBtZp8` |
| Check it by | Verifying the **signature** with the AS's public key (**JWKS**), with no call to the AS | Calling the AS's **introspection** endpoint (RFC 7662) |
| Speed | ⚡ Fast, works offline | Needs a network call per request (cache it) |
| Revocation | Hard: valid until `exp`, so keep tokens short-lived | Instant |
| Typical | Keycloak, Microservices | Some big providers, high-security setups |

**A decoded JWT access token** (Keycloak example):
```json
{
  "iss": "http://localhost:8180/realms/lsb",      // issuer (who created it)
  "sub": "f3a1c2d4-...",                           // subject (user id)
  "aud": "user-service",                           // audience (who it's for)
  "exp": 1796457600,                               // expiry (Unix time)
  "iat": 1796457300,                               // issued at
  "azp": "web-app",                                // client that requested it
  "scope": "openid profile users.read",
  "realm_access": { "roles": ["USER"] },
  "preferred_username": "alice"
}
```

**Sending it:** the **Bearer** scheme (RFC 6750). Whoever holds the token can use it, so always use HTTPS.
```http
GET /users/1 HTTP/1.1
Host: user-service
Authorization: Bearer eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9...
```
Error responses: `401 Unauthorized` with `WWW-Authenticate: Bearer error="invalid_token"` means the token is missing, invalid or expired. `403 Forbidden` with `error="insufficient_scope"` means the token is valid but lacks the scope.

### Scopes

A **scope** limits **what** the token can do. The client asks for scopes, the user agrees to them, and the token carries the scopes that were granted.
```
scope=openid profile email users.read orders.write
```
- Scope names are **defined by the AS or the API** (`repo`, `read:user`, `photos.readonly`…).
- The resource server checks them. In Spring, scope `users.read` becomes authority **`SCOPE_users.read`**.
- **Scopes ≠ roles:** scopes are *what the app may do for the user*; roles are *what the user may do*. APIs often check both.

### Clients: confidential vs. public

| | **Confidential client** | **Public client** |
|---|---|---|
| Can keep a secret? | ✅ Yes: runs on a server | ❌ No: code runs on the user's device |
| Examples | Spring MVC web app, API Gateway (BFF), backend service | SPA (React/Angular), mobile app, desktop app, CLI |
| Authenticates to the AS with | `client_secret`, `private_key_jwt`, or mTLS | Nothing; uses **PKCE** instead |

Every client is **registered** with the AS and gets a **`client_id`** and **allowed redirect URIs**. Confidential clients also get a secret.

### Grant types (flows)

A **grant type** is the method a client uses to get a token.

| Grant | Use for | Status |
|---|---|---|
| **Authorization Code + PKCE** | **Users** logging in through web apps, SPAs and mobile apps | ✅ **Recommended** for every user login |
| **Client Credentials** | **Machine to machine**: service calling service, cron jobs (no user involved) | ✅ Recommended |
| **Refresh Token** | Getting a new access token when the old one expires | ✅ |
| **Device Authorization** (RFC 8628) | Devices without a browser or keyboard: TV, CLI (`gh auth login`) | ✅ |
| **Token Exchange** (RFC 8693) | Swapping a token for another one (delegation across services) | ✅ Advanced |
| ~~Implicit~~ | Old SPAs: token returned in the URL fragment | ❌ **Deprecated**: tokens leak through URLs and history. Use Code + PKCE |
| ~~Resource Owner Password~~ | App collects the username and password itself | ❌ **Deprecated**: defeats the purpose of OAuth |

**Which grant?**
```
Is a user involved?
 ├─ No  → Client Credentials
 └─ Yes → Does the device have a browser?
           ├─ No  → Device Authorization
           └─ Yes → Authorization Code + PKCE
                    (confidential clients also send client_secret)
```

**PKCE (Proof Key for Code Exchange, pronounced "pixy")** stops someone who **intercepts the authorization code** from using it:
```
1. Client generates a random code_verifier   = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
2. Client sends   code_challenge = BASE64URL(SHA256(code_verifier)), method=S256   → in the /authorize request
3. Client later sends code_verifier                                              → in the /token request
4. AS checks SHA256(verifier) == challenge  → only the app that started the flow can redeem the code
```

### Endpoints

| Endpoint | Used by | Purpose |
|---|---|---|
| **`/authorize`** | Browser (front channel) | User logs in and consents; AS redirects back with a `code` |
| **`/token`** | Client (back channel) | Swap code, refresh token or client credentials for tokens |
| `/introspect` (RFC 7662) | Resource server | "Is this opaque token valid?" |
| `/revoke` (RFC 7009) | Client | Revoke a token on logout |
| **`/userinfo`** (OIDC) | Client | Get the user's profile claims |
| **`/.well-known/openid-configuration`** (OIDC discovery) | Everyone | Lists every endpoint and capability |
| **`jwks_uri`** | Resource server, client | Public keys for checking JWT signatures |
| `/logout` (end_session) | Browser | Single logout (OIDC RP-initiated logout) |

Keycloak URLs: `http://localhost:8180/realms/{realm}/protocol/openid-connect/{auth|token|userinfo|certs|logout}`

---

## 2. Understand OpenID Connect

**OpenID Connect (OIDC)** is an **identity layer on top of OAuth 2.0**. OAuth2 says *what the app may access*. OIDC adds *who the user is*, in a standard way. This is what powers **"Sign in with Google / Microsoft / Apple"** and SSO.

```
┌───────────────────────────────────────────┐
│ OpenID Connect: ID Token, UserInfo,       │  ← authentication (identity)
│ discovery, standard claims, logout        │
├───────────────────────────────────────────┤
│ OAuth 2.0: access tokens, scopes, grants  │  ← authorization (access)
├───────────────────────────────────────────┤
│ HTTP + TLS, JSON, JWT (JOSE)              │
└───────────────────────────────────────────┘
```

### Authentication vs. authorization

| | **Authentication (AuthN)** | **Authorization (AuthZ)** |
|---|---|---|
| Question | **Who are you?** | **What are you allowed to do?** |
| Protocol | **OpenID Connect** (also SAML) | **OAuth 2.0** |
| Result | **ID Token** (identity of the user) | **Access Token** (permission to call APIs) |
| Consumed by | **Client** app | **Resource server** (API) |
| HTTP error | 401 | 403 |

> ❌ **Don't use a plain OAuth2 access token as proof of login.** Access tokens are meant for the API, may be opaque, and the audience may be a different app. Use OIDC's **ID token**, whose audience is your client.

### What OIDC adds

| Feature | Meaning |
|---|---|
| **`openid` scope** | Requesting `scope=openid` makes the request an OIDC request |
| **ID Token** | A signed **JWT** about the login: who, when, how, and for which client |
| **Standard scopes and claims** | `profile` (name, picture…), `email`, `address`, `phone` |
| **UserInfo endpoint** | `GET /userinfo` with the access token returns profile claims |
| **Discovery** | `/.well-known/openid-configuration` lets clients configure themselves from just the **issuer URL** |
| **Dynamic client registration** | Clients can register themselves through an API |
| **Session management / logout** | RP-initiated logout, back-channel and front-channel logout (SSO logout) |
| `nonce` | Ties the ID token to the login request; stops replay attacks |

**OIDC terms:** **OpenID Provider (OP)** = authorization server (Keycloak). **Relying Party (RP)** = the client app. **End-User** = resource owner.

**Standard scopes give these claims:**
| Scope | Claims |
|---|---|
| `openid` (required) | `sub` |
| `profile` | `name`, `given_name`, `family_name`, `preferred_username`, `picture`, `locale`, `updated_at`… |
| `email` | `email`, `email_verified` |
| `address` | `address` |
| `phone` | `phone_number`, `phone_number_verified` |

### The ID Token

```json
// header
{ "alg": "RS256", "kid": "abc123", "typ": "JWT" }
// payload
{
  "iss": "http://localhost:8180/realms/lsb",   // must equal the expected issuer
  "sub": "f3a1c2d4-...",                        // stable, unique user ID: use this as the user key
  "aud": "web-app",                             // must contain YOUR client_id
  "exp": 1796457600,
  "iat": 1796457300,
  "auth_time": 1796457290,                      // when the user actually logged in
  "nonce": "n-0S6_WzA2Mj",                      // must equal the nonce you sent
  "acr": "1", "amr": ["pwd", "otp"],           // how they authenticated (MFA, etc.)
  "name": "Alice Smith",
  "email": "alice@example.com",
  "email_verified": true
}
```

**What the client must check** (Spring Security does this for you):
1. Signature is valid with a key from the provider's JWKS (`kid` picks the key).
2. `iss` matches the provider.
3. `aud` contains your `client_id`.
4. `exp` hasn't passed (and `iat` is reasonable).
5. `nonce` matches the one you sent.

**ID token vs. access token:**
| | ID Token | Access Token |
|---|---|---|
| Spec | OIDC | OAuth2 |
| Audience | The **client** | The **API** (resource server) |
| Format | Always a JWT | JWT or opaque |
| Content | User identity and login info | Scopes/permissions for API access |
| Send to APIs? | ❌ Never | ✅ `Authorization: Bearer` |

### Discovery and JWKS

```powershell
curl http://localhost:8180/realms/lsb/.well-known/openid-configuration
```
```json
{
  "issuer": "http://localhost:8180/realms/lsb",
  "authorization_endpoint": ".../protocol/openid-connect/auth",
  "token_endpoint": ".../protocol/openid-connect/token",
  "userinfo_endpoint": ".../protocol/openid-connect/userinfo",
  "jwks_uri": ".../protocol/openid-connect/certs",
  "end_session_endpoint": ".../protocol/openid-connect/logout",
  "grant_types_supported": ["authorization_code", "refresh_token", "client_credentials", "..."],
  "scopes_supported": ["openid", "profile", "email", "..."],
  "code_challenge_methods_supported": ["plain", "S256"]
}
```
This is why Spring Boot needs only **one property**, `issuer-uri`. It reads the discovery document and finds the JWKS and every endpoint by itself.

---

## 3. Understand the Abstract Protocol Flow

### The abstract flow (RFC 6749 §1.2)

The OAuth2 spec describes the interaction between the four roles **at a high level**. Every concrete grant type is one way of doing steps A–B.

```
     +--------+                               +---------------+
     |        |--(A)- Authorization Request ->|   Resource    |
     |        |                               |     Owner     |
     |        |<-(B)-- Authorization Grant ---|    (user)     |
     |        |                               +---------------+
     |        |
     |        |                               +---------------+
     |        |--(C)-- Authorization Grant -->| Authorization |
     | Client |                               |     Server    |
     |        |<-(D)----- Access Token -------|   (Keycloak)  |
     |        |                               +---------------+
     |        |
     |        |                               +---------------+
     |        |--(E)----- Access Token ------>|    Resource   |
     |        |                               |     Server    |
     |        |<-(F)--- Protected Resource ---| (user-service)|
     +--------+                               +---------------+
```

| Step | What happens | Explanation |
|---|---|---|
| **(A) Authorization Request** | Client asks the **resource owner** for permission | Usually *indirectly*: the client redirects the user's browser to the authorization server, which asks on its behalf (best practice) |
| **(B) Authorization Grant** | Resource owner **grants** permission | The client receives a **grant**, a credential representing the user's consent. Its type depends on the flow: an **authorization code**, client credentials, a device code, or a refresh token |
| **(C) Grant → AS** | Client **presents the grant** to the authorization server and **authenticates itself** (`client_id` + secret, or PKCE verifier) | Happens on the back channel (server to server), not through the browser |
| **(D) Access Token** | AS **checks** the grant and client, then **issues an access token** (plus optional refresh and ID tokens) | |
| **(E) Token → RS** | Client calls the **resource server** with `Authorization: Bearer <token>` | |
| **(F) Protected Resource** | RS **checks the token** (signature, `exp`, `iss`, `aud`, scopes) and **returns the data** | |

**Key ideas in the abstract flow:**
- The **client never sees the user's password**. The user logs in only at the authorization server.
- The **grant** (B) is separate from the **token** (D). This lets the token be issued over a secure back channel after the client proves who it is.
- The **resource server trusts the authorization server**, not the client. It only needs to verify tokens (JWKS or introspection).
- Roles can be combined. For example, the AS and RS might be one system (GitHub). In client credentials, the client **is** the resource owner.

**Abstract steps mapped to each grant:**
| Grant | (A)+(B): how the client gets the grant | (C): what it sends to `/token` |
|---|---|---|
| Authorization Code + PKCE | Browser redirect to `/authorize`; user logs in and consents; redirect back with `?code=` | `code` + `code_verifier` (+ secret) |
| Client Credentials | *Skipped*: the client acts for itself | `client_id` + `client_secret` |
| Device Authorization | Device shows a code; user approves on their phone | `device_code` (polling) |
| Refresh Token | Got earlier in step (D) | `refresh_token` |
| ~~Password~~ | User types the password into the client ❌ | username + password |

### Concrete example: Authorization Code + PKCE

The real flow for a user logging into a web app, with Keycloak as the AS. It also shows the **front channel** (through the browser) and the **back channel** (server to server).

```
 User/Browser             Client (web app / gateway)          Keycloak (AS)            user-service (RS)
     │  1. click "Login"          │                                  │                          │
     │───────────────────────────►│                                  │                          │
     │                            │ generate state, nonce,           │                          │
     │                            │ code_verifier → code_challenge   │                          │
     │  2. 302 Redirect to /authorize?response_type=code&client_id=web-app                      │
     │◄───────────────────────────│   &redirect_uri=...&scope=openid profile users.read         │
     │                            │   &state=xyz&nonce=n1&code_challenge=E9Mel...&method=S256   │
     │  3. GET /authorize ──────────────────────────────────────────►│      (A)                 │
     │  4. login page + consent ◄────────────────────────────────────│                          │
     │  5. user enters credentials (only at Keycloak!) ─────────────►│                          │
     │  6. 302 redirect_uri?code=SplxlOBe&state=xyz ◄────────────────│      (B) grant = code    │
     │───────────────────────────►│ 7. check state == xyz            │                          │
     │                            │ 8. POST /token  (back channel)   │                          │
     │                            │   grant_type=authorization_code  │                          │
     │                            │   code=SplxlOBe&code_verifier=…  │                          │
     │                            │   client_id + client_secret ────►│      (C)                 │
     │                            │ 9. { access_token, id_token,     │                          │
     │                            │      refresh_token, expires_in }◄│      (D)                 │
     │                            │ 10. validate id_token → user logged in (session)            │
     │                            │ 11. GET /users  Authorization: Bearer <access_token> ──────►│ (E)
     │                            │                                  │  12. verify JWT via JWKS │
     │                            │◄──────────────────────────────────────────── 200 [users] ───│ (F)
     │  13. page with data ◄──────│                                  │                          │
```

**Authorization request (step 2):**
```
GET http://localhost:8180/realms/lsb/protocol/openid-connect/auth
    ?response_type=code
    &client_id=web-app
    &redirect_uri=http://localhost:8080/login/oauth2/code/keycloak
    &scope=openid%20profile%20users.read
    &state=xyz                       ← CSRF protection: client checks it on return
    &nonce=n1                        ← ties the ID token to this login
    &code_challenge=E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM
    &code_challenge_method=S256
```

**Token request (step 8)** and **response (step 9):**
```http
POST /realms/lsb/protocol/openid-connect/token
Content-Type: application/x-www-form-urlencoded
Authorization: Basic base64(web-app:secret)

grant_type=authorization_code&code=SplxlOBe&redirect_uri=http://localhost:8080/login/oauth2/code/keycloak
&code_verifier=dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk
```
```json
{
  "access_token": "eyJhbGciOiJSUzI1NiJ9...",
  "token_type": "Bearer",
  "expires_in": 300,
  "refresh_token": "eyJhbGciOiJIUzUxMiJ9...",
  "refresh_expires_in": 1800,
  "id_token": "eyJhbGciOiJSUzI1NiJ9...",
  "scope": "openid profile users.read"
}
```

**Why the code detour instead of returning the token straight away?** The redirect goes through the **browser**, where URLs can leak through history, logs and the Referer header. Only a **short-lived, single-use code** travels there. The **tokens** are sent over the **back channel**, and only to a client that proves who it is (secret and/or PKCE).

### Client Credentials (service to service)

There's no user, so steps (A)/(B) are skipped. The client asks for a token for itself.
```
order-service (client)                     Keycloak                 user-service (RS)
     │ POST /token                             │                           │
     │ grant_type=client_credentials           │                           │
     │ client_id=order-service&client_secret=… ─►  (C)                     │
     │◄──────────── { access_token } ──────────│  (D)  (no refresh token)  │
     │ GET /users/1  Bearer <token> ───────────────────────────────────────►│ (E)
     │◄─────────────────────────────────────────────────────── 200 ────────│ (F)
```
```powershell
curl -X POST http://localhost:8180/realms/lsb/protocol/openid-connect/token `
  -d grant_type=client_credentials -d client_id=order-service -d client_secret=<secret>
```

### Refresh Token flow

```
Client ──GET /users  Bearer <expired access token>──► RS ──401 invalid_token
Client ──POST /token grant_type=refresh_token&refresh_token=…──► AS
Client ◄── new access_token (+ new refresh_token if rotation is on) ── AS
Client ──GET /users  Bearer <new token>──► RS ──200
```
Short-lived access tokens limit the damage if one is stolen. The refresh token keeps the user logged in, and it is never sent to APIs.

**Security checklist (RFC 9700):**
- ✅ Use Authorization Code **+ PKCE (S256)** for every client, confidential ones too
- ✅ Register **exact redirect URIs** (no wildcards); check `state` and `nonce`
- ✅ HTTPS everywhere; short-lived access tokens; rotate refresh tokens
- ✅ Resource servers check `iss`, `aud`, `exp`, signature, and scopes
- ✅ SPAs: prefer the **BFF pattern** (gateway holds tokens, browser holds a session cookie) instead of storing tokens in `localStorage`
- ❌ No Implicit or Password grants; no tokens in URLs; never send the ID token to APIs

---

## 4. OAuth2 in Spring Boot and This Project

| Role | Spring Boot 4.2 starter | Main config |
|---|---|---|
| **Client** (login, calling APIs) | `spring-boot-starter-security-oauth2-client` | `spring.security.oauth2.client.registration.*` / `.provider.*` |
| **Resource Server** (protect an API) | `spring-boot-starter-security-oauth2-resource-server` | `spring.security.oauth2.resourceserver.jwt.issuer-uri` |
| **Authorization Server** (be your own AS) | `spring-boot-starter-security-oauth2-authorization-server` (Spring Authorization Server) | `spring.security.oauth2.authorizationserver.*` |

**Resource server** (e.g. `user-service`):
```yaml
spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: http://keycloak:8080/realms/lsb      # discovery → JWKS
          audiences: user-service                         # check aud
```
```java
@Configuration
@EnableWebSecurity
class SecurityConfig {
    @Bean
    SecurityFilterChain api(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health").permitAll()
                .requestMatchers(HttpMethod.GET, "/users/**").hasAuthority("SCOPE_users.read")
                .anyRequest().authenticated())
            .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()))
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .csrf(csrf -> csrf.disable());
        return http.build();
    }
}
```

**Client with OIDC login** (e.g. a web app or the gateway as a BFF):
```yaml
spring:
  security:
    oauth2:
      client:
        registration:
          keycloak:
            client-id: web-app
            client-secret: ${WEB_APP_SECRET}
            authorization-grant-type: authorization_code
            scope: openid, profile, email, users.read
            redirect-uri: "{baseUrl}/login/oauth2/code/{registrationId}"
        provider:
          keycloak:
            issuer-uri: http://localhost:8180/realms/lsb
```
```java
http.oauth2Login(Customizer.withDefaults())        // the whole Authorization Code flow (PKCE included)
    .oauth2Client(Customizer.withDefaults());

@GetMapping("/me")
Map<String, Object> me(@AuthenticationPrincipal OidcUser user) {
    return Map.of("sub", user.getSubject(), "name", user.getFullName(), "email", user.getEmail());
}
```

**Client credentials** (service calling service, e.g. `spring-microservice` → `user-service`): register a client with `authorization-grant-type: client_credentials`. Spring Security 7 can then attach the token to `RestClient` automatically with `OAuth2ClientHttpRequestInterceptor`, or to Feign with an interceptor.

**Planned architecture for this project:**
```
Browser ──login (Auth Code + PKCE)──► Keycloak (AS / OpenID Provider)
   │ session cookie                        ▲ JWKS
   ▼                                       │
API Gateway (OAuth2 Client / BFF) ──Bearer JWT──► spring-microservice (RS) ──client credentials JWT──► user-service (RS)
```

For setting up Keycloak itself (realm, clients, roles, Docker Compose), see [Keycloak.md](Keycloak.md).

See also: [Keycloak.md](Keycloak.md) · [API-Gateway.md](API-Gateway.md) · [FeignClient.md](FeignClient.md) · [Microservices.md](Microservices.md)
