# ENABLE_AUTH Feature Flag

## Overview
The `ENABLE_AUTH` feature flag allows you to toggle JWT authentication and authorization on/off globally. When disabled, all authentication and authorization checks are bypassed, allowing unrestricted access to all endpoints. This is useful for security testing with tools like OWASP ZAP.

## Configuration

### Property
```properties
security.auth.enabled=${ENABLE_AUTH:true}
```

**Default**: `true` (authentication enabled)

### How to Set

#### 1. Environment Variable (Recommended for Runtime)
```bash
# Linux/Mac
export ENABLE_AUTH=false
./mvnw spring-boot:run

# Windows PowerShell
$env:ENABLE_AUTH = "false"
.\mvnw.cmd spring-boot:run

# Windows Command Prompt
set ENABLE_AUTH=false
mvnw.cmd spring-boot:run
```

#### 2. Application Properties File
Edit `src/main/resources/application.properties`:
```properties
security.auth.enabled=false
```

#### 3. System Property (Runtime)
```bash
./mvnw spring-boot:run -Dsecurity.auth.enabled=false
```

#### 4. Command-line Override (Runtime)
```bash
java -jar target/demo-0.0.1-SNAPSHOT.jar --security.auth.enabled=false
```

## Behavior

### When `ENABLE_AUTH=true` (Default - Production Mode)
- ✅ JWT authentication is **required** for protected endpoints
- ✅ Authorization checks are **enforced** at URL and method level
- ✅ Public endpoints (`/login`, `/register`, `/actuator/health`) remain accessible
- ✅ Invalid or missing tokens are **rejected**
- ✅ Role-based access control (`@PreAuthorize`, `@Secured`) is **enforced**

**Protected endpoints require valid JWT token:**
```bash
curl -H "Authorization: Bearer <valid-jwt-token>" http://localhost:8080/api/...
```

### When `ENABLE_AUTH=false` (Testing Mode)
- ✅ All endpoints are **publicly accessible**
- ✅ No JWT token required
- ✅ All role checks are **bypassed** (every request gets all roles)
- ✅ No authentication or authorization failures possible
- ⚠️ **NOT suitable for production**

**Example - Access protected endpoints without token:**
```bash
curl http://localhost:8080/api/products
curl http://localhost:8080/api/admin/users
```

## Implementation Details

### Modified Files

#### 1. `src/main/resources/application.properties`
- Added `security.auth.enabled` property

#### 2. `src/main/java/com/example/demo/config/SecurityBeansConfig.java`
**Changes:**
- Injected `authEnabled` flag from properties
- Conditionally configure URL-level authorization rules
- Only add JWT filter when auth is enabled
- Comments mark auth control points

**Key code:**
```java
.authorizeHttpRequests(auth -> {
    if (!authEnabled) {
        // When auth is disabled, allow all requests
        auth.anyRequest().permitAll();
    } else {
        // Normal authorization rules when auth is enabled
        // ...
    }
})

if (authEnabled) {
    http.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
}
```

#### 3. `src/main/java/com/example/demo/security/JwtAuthenticationFilter.java`
**Changes:**
- Injected `authEnabled` flag from properties
- When disabled, set anonymous authentication with all roles
- This bypasses method-level `@PreAuthorize` checks

**Key code:**
```java
if (!authEnabled) {
    // Set anonymous principal with all roles to bypass @PreAuthorize checks
    UsernamePasswordAuthenticationToken anonymousAuth = 
        new UsernamePasswordAuthenticationToken(
            "anonymous",
            null,
            List.of(
                new SimpleGrantedAuthority("ROLE_ADMIN"),
                new SimpleGrantedAuthority("ROLE_USER"),
                new SimpleGrantedAuthority("ROLE_VENDOR")
            ));
    SecurityContextHolder.getContext().setAuthentication(anonymousAuth);
}
```

## Use Cases

### 1. OWASP ZAP Testing
```bash
export ENABLE_AUTH=false
./mvnw spring-boot:run
# Now OWASP ZAP can scan all endpoints without needing valid tokens
```

### 2. Development / Local Testing
```bash
# Start backend with auth disabled for quick testing
set ENABLE_AUTH=false
mvnw.cmd spring-boot:run

# Frontend can make requests without token handling
curl http://localhost:8080/api/products
```

### 3. Integration Testing
```bash
# Run tests with auth disabled to focus on business logic
./mvnw test -Dsecurity.auth.enabled=false
```

### 4. Security Scanning Tools
```bash
# Allow tools like Burp Suite, Postman, or custom scanners to access all endpoints
ENABLE_AUTH=false java -jar target/demo-0.0.1-SNAPSHOT.jar
```

## Security Notes

⚠️ **IMPORTANT**
- **NEVER** set `ENABLE_AUTH=false` in production
- This flag completely bypasses all security checks
- Only use in development, testing, or controlled security testing environments
- Default is `true` for safety
- Remove this flag or ensure it's always `true` before deploying to production

## Verification

### Check Current Setting
When the app starts, look for log entries confirming auth state:
- With auth enabled: Normal JWT validation logs
- With auth disabled: Requests pass through with anonymous/full role access

### Test Without Token
```bash
# With ENABLE_AUTH=false, this should work:
curl http://localhost:8080/api/products

# With ENABLE_AUTH=true (default), this will fail:
# curl: (52) Empty reply from server
```

### Test With Token (Auth Enabled)
```bash
# Get a token first
TOKEN=$(curl -X POST http://localhost:8080/login -d "..." | jq -r '.token')

# Use token for protected endpoints
curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/products
```

## Rollback

To re-enable authentication:
1. Remove/comment out `ENABLE_AUTH` environment variable
2. Or set `security.auth.enabled=true` in properties
3. Restart the application

Changes are automatically applied on restart — no code changes needed.

## Design Philosophy

This implementation follows these principles:
- **Single Responsibility**: Auth flag is checked in exactly 2 places (filter and config)
- **No Code Duplication**: Uses conditional logic instead of duplicate auth/no-auth chains
- **Production-Safe**: Default is `true` (auth enabled) — secure by default
- **Clean Comments**: `// AUTH CONTROL:` markers show exactly where auth is controlled
- **Minimal Changes**: Only security-related files were modified
