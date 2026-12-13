# Timber Management System — REST API Integration Guide

Base URL (Local / Docker): `http://localhost:8080`  
Swagger UI: `http://localhost:8080/swagger-ui/index.html`

---

## 1. Authentication & Headers

All endpoints except `/api/auth/login` require a valid JWT Bearer token in the `Authorization` header.

```http
Authorization: Bearer <your_jwt_token>
Content-Type: application/json
```

### Default Seeded Accounts
| Role | Username | Default Password | Access Level |
| :--- | :--- | :--- | :--- |
| `ROLE_ADMIN` | `admin` | `admin123` | Full system access + User management + Password resets |
| `ROLE_YARD_MANAGER` | `yardmanager` | `yard123` | Inventory management + Stock In/Out + Audit history + Own profile |

---

## 2. Standard HTTP Status & Error Codes

| Status Code | Meaning | Common Cause |
| :--- | :--- | :--- |
| `200 OK` | Request succeeded | Successful GET, PUT, PATCH, DELETE, or Login |
| `201 Created` | Resource created | Successful user registration (`POST /api/auth/register`) |
| `400 Bad Request` | Validation / business rule error | Invalid role, deleting own account, wrong current password, insufficient stock |
| `401 Unauthorized` | Authentication failed | Invalid login credentials |
| `403 Forbidden` | Access denied | Missing/expired JWT token or `YARD_MANAGER` calling an `ADMIN`-only endpoint |
| `404 Not Found` | Resource missing | User ID or Timber Item ID does not exist |
| `409 Conflict` | Duplicate resource | Username already exists during registration |

### Standard Error Response Format
```json
{
  "error": "Descriptive error message"
}
```

---

## 3. Authentication & User Management (`/api/auth`)

### 3.1 Login (Public)
* **Endpoint:** `POST /api/auth/login`
* **Access:** Public
* **Request Body:**
```json
{
  "username": "admin",
  "password": "admin123"
}
```
* **Response (`200 OK`):**
```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9...",
  "username": "admin",
  "role": "ROLE_ADMIN"
}
```

### 3.2 Get Current User Profile
* **Endpoint:** `GET /api/auth/me`
* **Access:** `ROLE_ADMIN`, `ROLE_YARD_MANAGER`
* **Response (`200 OK`):**
```json
{
  "id": 1,
  "username": "admin",
  "role": "ROLE_ADMIN"
}
```

### 3.3 Change Own Password
* **Endpoint:** `PATCH /api/auth/change-password`
* **Access:** `ROLE_ADMIN`, `ROLE_YARD_MANAGER`
* **Request Body:**
```json
{
  "currentPassword": "admin123",
  "newPassword": "newSecurePassword123"
}
```
* **Response (`200 OK`):**
```json
{
  "message": "Password updated successfully"
}
```

### 3.4 Register New User (Admin Only)
* **Endpoint:** `POST /api/auth/register`
* **Access:** `ROLE_ADMIN`
* **Request Body:**
```json
{
  "username": "manager2",
  "password": "password123",
  "role": "YARD_MANAGER"
}
```
* **Response (`201 Created`):**
```json
{
  "message": "User registered successfully",
  "id": 3,
  "username": "manager2",
  "role": "ROLE_YARD_MANAGER"
}
```

### 3.5 List All Registered Users (Admin Only)
* **Endpoint:** `GET /api/auth/users`
* **Access:** `ROLE_ADMIN`
* **Response (`200 OK`):**
```json
[
  {
    "id": 1,
    "username": "admin",
    "role": "ROLE_ADMIN"
  },
  {
    "id": 2,
    "username": "yardmanager",
    "role": "ROLE_YARD_MANAGER"
  }
]
```

### 3.6 Reset User Password (Admin Only)
* **Endpoint:** `PATCH /api/auth/users/{id}/reset-password`
* **Access:** `ROLE_ADMIN`
* **Request Body:**
```json
{
  "newPassword": "tempPassword456"
}
```
* **Response (`200 OK`):**
```json
{
  "message": "Password reset successfully for user 'yardmanager'"
}
```

### 3.7 Delete User (Admin Only)
* **Endpoint:** `DELETE /api/auth/users/{id}`
* **Access:** `ROLE_ADMIN` (Cannot delete own active account)
* **Response (`200 OK`):**
```json
{
  "message": "User 'manager2' deleted successfully"
}
```

---

## 4. Dashboard Analytics (`/api/timber/summary`)

### 4.1 Get Dashboard KPI Summary
* **Endpoint:** `GET /api/timber/summary`
* **Access:** `ROLE_ADMIN`, `ROLE_YARD_MANAGER`
* **Response (`200 OK`):**
```json
{
  "totalItems": 5,
  "totalCubicFt": 165.5,
  "totalStockValue": 1652080.0,
  "lowStockCount": 2,
  "totalStockInAmount": 900000.0,
  "totalStockOutAmount": 300000.0
}
```

---

## 5. Timber Inventory Management (`/api/timber`)

### 5.1 Get All Timber Items (Paginated / Filtered)
* **Endpoint:** `GET /api/timber`
* **Access:** `ROLE_ADMIN`, `ROLE_YARD_MANAGER`
* **Query Parameters (Optional):** `page` (default `0`), `size` (default `10`), `species`, `grade`

### 5.2 Get Single Timber Item
* **Endpoint:** `GET /api/timber/{id}`
* **Access:** `ROLE_ADMIN`, `ROLE_YARD_MANAGER`

### 5.3 Create Timber Item
* **Endpoint:** `POST /api/timber`
* **Access:** `ROLE_ADMIN`, `ROLE_YARD_MANAGER`
* **Request Body:**
```json
{
  "species": "Teak",
  "grade": "Grade A",
  "dimensions": "12ft x 6in x 2in",
  "volumeCubicFt": 45.0,
  "unitPrice": 12500.0,
  "supplier": "Kandy Timber Mill"
}
```

### 5.4 Update Timber Item
* **Endpoint:** `PUT /api/timber/{id}`
* **Access:** `ROLE_ADMIN`, `ROLE_YARD_MANAGER`

### 5.5 Delete Timber Item (Admin Only)
* **Endpoint:** `DELETE /api/timber/{id}`
* **Access:** `ROLE_ADMIN`

---

## 6. Stock Transactions & Audit Log (`/api/timber/transactions`)

### 6.1 Record Stock In / Stock Out
* **Endpoint:** `POST /api/timber/{id}/stock-in` or `POST /api/timber/{id}/stock-out`
* **Access:** `ROLE_ADMIN`, `ROLE_YARD_MANAGER`
* **Request Body:**
```json
{
  "quantityCubicFt": 10.0,
  "notes": "Restocked from Matale sawmill"
}
```

### 6.2 Get Audit Transaction History
* **Endpoint:** `GET /api/timber/transactions`
* **Access:** `ROLE_ADMIN`, `ROLE_YARD_MANAGER`
* **Query Parameters:** `page` (default `0`), `size` (default `10`)

---

## 7. Next.js Fetch Helper Example (`lib/api.ts`)

```typescript
const API_BASE_URL = process.env.NEXT_PUBLIC_API_URL || "http://localhost:8080";

export async function apiFetch<T>(
  endpoint: string,
  options: RequestInit = {}
): Promise<T> {
  const token = typeof window !== "undefined" ? localStorage.getItem("token") : null;

  const response = await fetch(`${API_BASE_URL}${endpoint}`, {
    ...options,
    headers: {
      "Content-Type": "application/json",
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...options.headers,
    },
  });

  const data = await response.json().catch(() => ({}));

  if (!response.ok) {
    throw new Error(data.error || `Request failed with status ${response.status}`);
  }

  return data as T;
}
```