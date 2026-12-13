# Next.js Frontend Integration Blueprint & Starter Kit

This guide provides the step-by-step integration plan and ready-to-use TypeScript/React starter files for connecting the Next.js (App Router) frontend to the Timber Management Spring Boot backend (`http://localhost:8080`).

---

## 1. Environment Setup (`.env.local`)

Create a `.env.local` file in the root of your Next.js project:

```env
NEXT_PUBLIC_API_URL=http://localhost:8080
```

---

## 2. Step-by-Step Connection Order

Connect features incrementally in this order:

1. **Auth & Profile:** `POST /api/auth/login`, `GET /api/auth/me`, `PATCH /api/auth/change-password`
2. **Dashboard KPIs:** `GET /api/timber/summary` (6 KPI cards)
3. **Timber Inventory CRUD:** `GET /api/timber` (pagination & filters), `POST`, `PUT`, `DELETE` (`ADMIN` only)
4. **Stock Movements & Audit Log:** `POST /api/timber/{id}/stock-in`, `POST /api/timber/{id}/stock-out`, `GET /api/timber/transactions`
5. **Admin User Management:** `GET /api/auth/users`, `POST /api/auth/register`, `PATCH /api/auth/users/{id}/reset-password`, `DELETE /api/auth/users/{id}`

---

## 3. TypeScript Interfaces (`types/timber.ts`)

```typescript
export type UserRole = "ROLE_ADMIN" | "ROLE_YARD_MANAGER";

export interface AuthResponse {
  token: string;
  username: string;
  role: UserRole;
}

export interface UserProfile {
  id?: number;
  username: string;
  role: UserRole;
}

export interface DashboardSummary {
  totalItems: number;
  totalCubicFt: number;
  totalStockValue: number;
  lowStockCount: number;
  totalStockInAmount: number;
  totalStockOutAmount: number;
}

export interface TimberItem {
  id: number;
  species: string;
  grade: string;
  dimensions: string;
  volumeCubicFt: number;
  unitPrice: number;
  supplier: string;
}

export interface StockTransaction {
  id: number;
  timberItemId: number;
  species: string;
  transactionType: "STOCK_IN" | "STOCK_OUT";
  quantityCubicFt: number;
  unitPriceAtTransaction: number;
  totalAmount: number;
  performedBy: string;
  notes: string;
  timestamp: string;
}
```

---

## 4. Centralized API Fetch Client (`lib/api.ts`)

Automatically attaches the JWT Bearer token and handles expired sessions (`401`).

```typescript
const API_BASE_URL = process.env.NEXT_PUBLIC_API_URL || "http://localhost:8080";

export async function apiFetch<T>(
  endpoint: string,
  options: RequestInit = {}
): Promise<T> {
  const token =
    typeof window !== "undefined" ? localStorage.getItem("timber_token") : null;

  const response = await fetch(`${API_BASE_URL}${endpoint}`, {
    ...options,
    headers: {
      "Content-Type": "application/json",
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...options.headers,
    },
  });

  if (response.status === 401 && typeof window !== "undefined") {
    localStorage.removeItem("timber_token");
    localStorage.removeItem("timber_user");
    window.location.href = "/login";
    throw new Error("Session expired. Please log in again.");
  }

  const data = await response.json().catch(() => ({}));

  if (!response.ok) {
    throw new Error(data.error || `Request failed with status ${response.status}`);
  }

  return data as T;
}
```

---

## 5. Authentication Context (`context/AuthContext.tsx`)

Wrap your root `app/layout.tsx` with `<AuthProvider>` to manage login state and role checks (`isAdmin`) globally.

```tsx
"use client";

import React, { createContext, useContext, useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { apiFetch } from "@/lib/api";
import { AuthResponse, UserProfile } from "@/types/timber";

interface AuthContextType {
  user: UserProfile | null;
  token: string | null;
  isLoading: boolean;
  isAdmin: boolean;
  login: (username: string, password: string) => Promise<void>;
  logout: () => void;
}

const AuthContext = createContext<AuthContextType undefined |>(undefined);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<UserProfile null |>(null);
  const [token, setToken] = useState<string | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const router = useRouter();

  useEffect(() => {
    const storedToken = localStorage.getItem("timber_token");
    const storedUser = localStorage.getItem("timber_user");

    if (storedToken && storedUser) {
      setToken(storedToken);
      setUser(JSON.parse(storedUser));
    }
    setIsLoading(false);
  }, []);

  const login = async (username: string, password: string) => {
    const data = await apiFetch<AuthResponse>("/api/auth/login", {
      method: "POST",
      body: JSON.stringify({ username, password }),
    });

    const profile: UserProfile = {
      username: data.username,
      role: data.role,
    };

    localStorage.setItem("timber_token", data.token);
    localStorage.setItem("timber_user", JSON.stringify(profile));

    setToken(data.token);
    setUser(profile);
    router.push("/dashboard");
  };

  const logout = () => {
    localStorage.removeItem("timber_token");
    localStorage.removeItem("timber_user");
    setToken(null);
    setUser(null);
    router.push("/login");
  };

  return (
    <AuthContext.Provider "ROLE_ADMIN", isAdmin: isLoading, login, logout, token, user, user?.role="==" value="{{" }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error("useAuth must be used within an AuthProvider");
  }
  return context;
}
```

---

## 6. Protected Route Component (`components/ProtectedRoute.tsx`)

Use this wrapper on dashboard pages (and pass `allowedRoles={["ROLE_ADMIN"]}` for Admin-only pages like `/dashboard/users`).

```tsx
"use client";

import { useEffect } from "react";
import { useRouter } from "next/navigation";
import { useAuth } from "@/context/AuthContext";
import { UserRole } from "@/types/timber";

interface ProtectedRouteProps {
  children: React.ReactNode;
  allowedRoles?: UserRole[];
}

export default function ProtectedRoute({
  children,
  allowedRoles,
}: ProtectedRouteProps) {
  const { user, token, isLoading } = useAuth();
  const router = useRouter();

  useEffect(() => {
    if (isLoading) return;

    if (!token || !user) {
      router.replace("/login");
      return;
    }

    if (allowedRoles && !allowedRoles.includes(user.role)) {
      router.replace("/dashboard");
    }
  }, [user, token, isLoading, allowedRoles, router]);

  if (isLoading || !token || !user) {
    return (
      <div className="flex min-h-screen items-center justify-center text-slate-600">
        Loading session...
      </div>
    );
  }

  if (allowedRoles && !allowedRoles.includes(user.role)) {
    return null;
  }

  return <>{children}</>;
}
```

---

## 7. Quick Usage Example in Next.js Pages

### Wrapping Root Layout (`app/layout.tsx`)
```tsx
import { AuthProvider } from "@/context/AuthContext";

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en">
      <body>
        <AuthProvider>{children}</AuthProvider>
      </body>
    </html>
  );
}
```

### Protecting an Admin-Only Page (`app/dashboard/users/page.tsx`)
```tsx
import ProtectedRoute from "@/components/ProtectedRoute";

export default function UsersPage() {
  return (
    <ProtectedRoute ROLE_ADMIN"]}" allowedRoles="{[">
      <div>Admin User Management Content</div>
    </ProtectedRoute>
  );
}
```