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

const AuthContext = createContext<AuthContextType | undefined>(undefined);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<UserProfile | null>(null);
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
    <AuthContext.Provider
      value={{
        user,
        token,
        isLoading,
        isAdmin: user?.role === "ROLE_ADMIN",
        login,
        logout,
      }}
    >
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
    <ProtectedRoute allowedRoles={["ROLE_ADMIN"]}>
      <div>Admin User Management Content</div>
    </ProtectedRoute>
  );
}
```

---

## 8. Dashboard KPI Cards Component (`components/DashboardKpiCards.tsx`)

Fetches live metrics from `GET /api/timber/summary` and renders all 6 KPI cards with a clean blue-and-slate palette.

```tsx
"use client";

import { useEffect, useState } from "react";
import { apiFetch } from "@/lib/api";
import { DashboardSummary } from "@/types/timber";

export default function DashboardKpiCards({ refreshTrigger = 0 }: { refreshTrigger?: number }) {
  const [summary, setSummary] = useState<DashboardSummary | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    apiFetch<DashboardSummary>("/api/timber/summary")
      .then(setSummary)
      .catch((err) => setError(err.message));
  }, [refreshTrigger]);

  if (error) {
    return <div className="rounded-lg bg-red-50 p-4 text-sm text-red-600">{error}</div>;
  }

  if (!summary) {
    return <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">Loading KPIs...</div>;
  }

  const cards = [
    { label: "Total Timber Varieties", value: summary.totalItems.toString(), accent: "border-blue-600" },
    { label: "Total Yard Volume", value: `${summary.totalCubicFt.toFixed(2)} cu.ft`, accent: "border-sky-600" },
    { label: "Total Stock Valuation", value: `LKR ${summary.totalStockValue.toLocaleString()}`, accent: "border-indigo-600" },
    { label: "Low Stock Alerts (≤ 25 cu.ft)", value: summary.lowStockCount.toString(), accent: "border-amber-500" },
    { label: "Total Stock-In (Purchases)", value: `LKR ${summary.totalStockInAmount.toLocaleString()}`, accent: "border-emerald-600" },
    { label: "Total Stock-Out (Sales)", value: `LKR ${summary.totalStockOutAmount.toLocaleString()}`, accent: "border-slate-700" },
  ];

  return (
    <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
      {cards.map((card) => (
        <div
          key={card.label}
          className={`rounded-xl border-l-4 ${card.accent} bg-white p-5 shadow-sm ring-1 ring-slate-200`}
        >
          <p className="text-xs font-medium uppercase tracking-wide text-slate-500">{card.label}</p>
          <p className="mt-2 text-2xl font-bold text-slate-900">{card.value}</p>
        </div>
      ))}
    </div>
  );
}
```

---

## 9. Stock In / Stock Out Modal (`components/StockMovementModal.tsx`)

Connects to `POST /api/timber/{id}/stock-in` and `POST /api/timber/{id}/stock-out` with automatic audit logging.

```tsx
"use client";

import { useState } from "react";
import { apiFetch } from "@/lib/api";
import { TimberItem } from "@/types/timber";

interface StockMovementModalProps {
  item: TimberItem;
  type: "STOCK_IN" | "STOCK_OUT";
  onClose: () => void;
  onSuccess: () => void;
}

export default function StockMovementModal({
  item,
  type,
  onClose,
  onSuccess,
}: StockMovementModalProps) {
  const [quantityCubicFt, setQuantityCubicFt] = useState("");
  const [notes, setNotes] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    setError(null);

    const endpoint =
      type === "STOCK_IN"
        ? `/api/timber/${item.id}/stock-in`
        : `/api/timber/${item.id}/stock-out`;

    try {
      await apiFetch(endpoint, {
        method: "POST",
        body: JSON.stringify({
          quantityCubicFt: parseFloat(quantityCubicFt),
          notes,
        }),
      });
      onSuccess();
      onClose();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : "Transaction failed");
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
      <div className="w-full max-w-md rounded-xl bg-white p-6 shadow-xl">
        <h3 className="text-lg font-semibold text-slate-900">
          {type === "STOCK_IN" ? "Record Stock In" : "Record Stock Out"} — {item.species}
        </h3>
        <p className="mt-1 text-sm text-slate-500">
          Available Stock: <span className="font-semibold text-slate-800">{item.volumeCubicFt} cu.ft</span>
        </p>

        {error && <div className="mt-3 rounded-md bg-red-50 p-3 text-sm text-red-600">{error}</div>}

        <form onSubmit={handleSubmit} className="mt-4 space-y-4">
          <div>
            <label className="block text-sm font-medium text-slate-700">Quantity (cu.ft)</label>
            <input
              type="number"
              step="0.01"
              min="0.01"
              required
              value={quantityCubicFt}
              onChange={(e) => setQuantityCubicFt(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-blue-600 focus:outline-none"
            />
          </div>

          <div>
            <label className="block text-sm font-medium text-slate-700">Notes / Reference</label>
            <input
              type="text"
              placeholder="e.g., Sawmill delivery or Customer invoice #104"
              value={notes}
              onChange={(e) => setNotes(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-blue-600 focus:outline-none"
            />
          </div>

          <div className="flex justify-end gap-2 pt-2">
            <button
              type="button"
              onClick={onClose}
              className="rounded-lg border border-slate-300 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={submitting}
              className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-medium text-white hover:bg-blue-700 disabled:opacity-50"
            >
              {submitting ? "Saving..." : "Confirm"}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
```

---

## 10. Paginated Timber Inventory Table (`components/TimberInventoryTable.tsx`)

Connects to `GET /api/timber` with pagination, species search, Stock In/Out triggers, and Admin-only delete (`DELETE /api/timber/{id}`).

```tsx
"use client";

import { useCallback, useEffect, useState } from "react";
import { apiFetch } from "@/lib/api";
import { useAuth } from "@/context/AuthContext";
import { TimberItem } from "@/types/timber";
import StockMovementModal from "./StockMovementModal";

interface PageResponse<T> {
  content: T[];
  totalPages: number;
  number: number;
}

export default function TimberInventoryTable({ onDataChanged }: { onDataChanged: () => void }) {
  const { isAdmin } = useAuth();
  const [items, setItems] = useState<TimberItem[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [speciesFilter, setSpeciesFilter] = useState("");
  const [modalState, setModalState] = useState<{
    item: TimberItem;
    type: "STOCK_IN" | "STOCK_OUT";
  } | null>(null);

  const loadItems = useCallback(async () => {
    const params = new URLSearchParams({
      page: page.toString(),
      size: "10",
    });
    if (speciesFilter.trim()) params.append("species", speciesFilter.trim());

    const res = await apiFetch<PageResponse<TimberItem> | TimberItem[]>(`/api/timber?${params}`);
    if (Array.isArray(res)) {
      setItems(res);
      setTotalPages(1);
    } else {
      setItems(res.content);
      setTotalPages(res.totalPages || 1);
    }
  }, [page, speciesFilter]);

  useEffect(() => {
    loadItems();
  }, [loadItems]);

  const handleDelete = async (id: number) => {
    if (!confirm("Are you sure you want to delete this timber item?")) return;
    await apiFetch(`/api/timber/${id}`, { method: "DELETE" });
    loadItems();
    onDataChanged();
  };

  return (
    <div className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
      <div className="mb-4 flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
        <h2 className="text-lg font-semibold text-slate-900">Timber Inventory</h2>
        <input
          type="text"
          placeholder="Filter by species (e.g. Teak)..."
          value={speciesFilter}
          onChange={(e) => {
            setPage(0);
            setSpeciesFilter(e.target.value);
          }}
          className="rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-blue-600 focus:outline-none"
        />
      </div>

      <div className="overflow-x-auto">
        <table className="w-full text-left text-sm">
          <thead className="border-b border-slate-200 bg-slate-50 text-xs uppercase text-slate-600">
            <tr>
              <th className="px-4 py-3">Species</th>
              <th className="px-4 py-3">Grade</th>
              <th className="px-4 py-3">Dimensions</th>
              <th className="px-4 py-3">Volume (cu.ft)</th>
              <th className="px-4 py-3">Unit Price (LKR)</th>
              <th className="px-4 py-3 text-right">Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {items.map((item) => (
              <tr key={item.id} className="hover:bg-slate-50">
                <td className="px-4 py-3 font-medium text-slate-900">{item.species}</td>
                <td className="px-4 py-3 text-slate-600">{item.grade}</td>
                <td className="px-4 py-3 text-slate-600">{item.dimensions}</td>
                <td className="px-4 py-3">
                  <span
                    className={`rounded-full px-2.5 py-0.5 text-xs font-medium ${
                      item.volumeCubicFt <= 25
                        ? "bg-amber-100 text-amber-800"
                        : "bg-blue-50 text-blue-700"
                    }`}
                  >
                    {item.volumeCubicFt} cu.ft
                  </span>
                </td>
                <td className="px-4 py-3 text-slate-700">{item.unitPrice.toLocaleString()}</td>
                <td className="px-4 py-3 text-right space-x-2">
                  <button
                    onClick={() => setModalState({ item, type: "STOCK_IN" })}
                    className="rounded bg-blue-600 px-2.5 py-1 text-xs font-medium text-white hover:bg-blue-700"
                  >
                    + In
                  </button>
                  <button
                    onClick={() => setModalState({ item, type: "STOCK_OUT" })}
                    className="rounded bg-slate-700 px-2.5 py-1 text-xs font-medium text-white hover:bg-slate-800"
                  >
                    - Out
                  </button>
                  {isAdmin && (
                    <button
                      onClick={() => handleDelete(item.id)}
                      className="rounded bg-red-600 px-2.5 py-1 text-xs font-medium text-white hover:bg-red-700"
                    >
                      Delete
                    </button>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="mt-4 flex items-center justify-between text-sm text-slate-600">
        <span>
          Page {page + 1} of {totalPages}
        </span>
        <div className="space-x-2">
          <button
            disabled={page === 0}
            onClick={() => setPage((p) => p - 1)}
            className="rounded border border-slate-300 px-3 py-1 disabled:opacity-40"
          >
            Previous
          </button>
          <button
            disabled={page + 1 >= totalPages}
            onClick={() => setPage((p) => p + 1)}
            className="rounded border border-slate-300 px-3 py-1 disabled:opacity-40"
          >
            Next
          </button>
        </div>
      </div>

      {modalState && (
        <StockMovementModal
          item={modalState.item}
          type={modalState.type}
          onClose={() => setModalState(null)}
          onSuccess={() => {
            loadItems();
            onDataChanged();
          }}
        />
      )}
    </div>
  );
}
```

---

## 11. Audit Transaction History Table (`components/TransactionHistoryTable.tsx`)

Connects to `GET /api/timber/transactions` with pagination to display every `STOCK_IN` and `STOCK_OUT` audit record along with the user who performed it.

```tsx
"use client";

import { useCallback, useEffect, useState } from "react";
import { apiFetch } from "@/lib/api";
import { StockTransaction } from "@/types/timber";

interface PageResponse<T> {
  content: T[];
  totalPages: number;
  number: number;
}

export default function TransactionHistoryTable({ refreshTrigger = 0 }: { refreshTrigger?: number }) {
  const [transactions, setTransactions] = useState<StockTransaction[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [loading, setLoading] = useState(true);

  const loadTransactions = useCallback(async () => {
    setLoading(true);
    try {
      const params = new URLSearchParams({
        page: page.toString(),
        size: "10",
      });
      const res = await apiFetch<PageResponse<StockTransaction> | StockTransaction[]>(
        `/api/timber/transactions?${params}`
      );
      if (Array.isArray(res)) {
        setTransactions(res);
        setTotalPages(1);
      } else {
        setTransactions(res.content);
        setTotalPages(res.totalPages || 1);
      }
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    loadTransactions();
  }, [loadTransactions, refreshTrigger]);

  return (
    <div className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
      <div className="mb-4 flex items-center justify-between">
        <h2 className="text-lg font-semibold text-slate-900">Stock Audit Trail</h2>
        <span className="text-xs text-slate-500">Latest movements first</span>
      </div>

      {loading ? (
        <p className="py-6 text-center text-sm text-slate-500">Loading audit logs...</p>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-slate-200 bg-slate-50 text-xs uppercase text-slate-600">
              <tr>
                <th className="px-4 py-3">Date & Time</th>
                <th className="px-4 py-3">Species</th>
                <th className="px-4 py-3">Type</th>
                <th className="px-4 py-3">Volume (cu.ft)</th>
                <th className="px-4 py-3">Total (LKR)</th>
                <th className="px-4 py-3">Performed By</th>
                <th className="px-4 py-3">Notes</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {transactions.map((tx) => (
                <tr key={tx.id} className="hover:bg-slate-50">
                  <td className="px-4 py-3 text-slate-600">
                    {new Date(tx.timestamp).toLocaleString()}
                  </td>
                  <td className="px-4 py-3 font-medium text-slate-900">{tx.species}</td>
                  <td className="px-4 py-3">
                    <span
                      className={`rounded-full px-2.5 py-0.5 text-xs font-medium ${
                        tx.transactionType === "STOCK_IN"
                          ? "bg-blue-50 text-blue-700"
                          : "bg-slate-200 text-slate-800"
                      }`}
                    >
                      {tx.transactionType === "STOCK_IN" ? "STOCK IN" : "STOCK OUT"}
                    </span>
                  </td>
                  <td className="px-4 py-3 text-slate-700">{tx.quantityCubicFt}</td>
                  <td className="px-4 py-3 font-medium text-slate-900">
                    {tx.totalAmount.toLocaleString()}
                  </td>
                  <td className="px-4 py-3 text-slate-600">{tx.performedBy}</td>
                  <td className="px-4 py-3 text-slate-500">{tx.notes || "-"}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <div className="mt-4 flex items-center justify-between text-sm text-slate-600">
        <span>
          Page {page + 1} of {totalPages}
        </span>
        <div className="space-x-2">
          <button
            disabled={page === 0}
            onClick={() => setPage((p) => p - 1)}
            className="rounded border border-slate-300 px-3 py-1 disabled:opacity-40"
          >
            Previous
          </button>
          <button
            disabled={page + 1 >= totalPages}
            onClick={() => setPage((p) => p + 1)}
            className="rounded border border-slate-300 px-3 py-1 disabled:opacity-40"
          >
            Next
          </button>
        </div>
      </div>
    </div>
  );
}
```

---

## 12. Admin User Management Component (`components/AdminUserManagement.tsx`)

Wrap this component inside `<ProtectedRoute ROLE_ADMIN"]}" allowedRoles="{[">`. Connects to `GET /api/auth/users`, `POST /api/auth/register`, `PATCH /api/auth/users/{id}/reset-password`, and `DELETE /api/auth/users/{id}`.

```tsx
"use client";

import { useEffect, useState } from "react";
import { apiFetch } from "@/lib/api";
import { useAuth } from "@/context/AuthContext";
import { UserProfile } from "@/types/timber";

export default function AdminUserManagement() {
  const { user: currentUser } = useAuth();
  const [users, setUsers] = useState<UserProfile[]>([]);
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [role, setRole] = useState<"YARD_MANAGER" | "ADMIN">("YARD_MANAGER");
  const [feedback, setFeedback] = useState<{ type: "ok" | "err"; text: string } | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const loadUsers = async () => {
    const list = await apiFetch<UserProfile[]>("/api/auth/users");
    setUsers(list);
  };

  useEffect(() => {
    loadUsers();
  }, []);

  const handleRegister = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    setFeedback(null);

    try {
      await apiFetch("/api/auth/register", {
        method: "POST",
        body: JSON.stringify({ username, password, role }),
      });
      setUsername("");
      setPassword("");
      setFeedback({ type: "ok", text: `User '${username}' registered successfully.` });
      loadUsers();
    } catch (err: unknown) {
      setFeedback({
        type: "err",
        text: err instanceof Error ? err.message : "Failed to register user",
      });
    } finally {
      setSubmitting(false);
    }
  };

  const handleResetPassword = async (id: number, targetUsername: string) => {
    const newPassword = prompt(`Enter new password for '${targetUsername}':`);
    if (!newPassword || !newPassword.trim()) return;

    try {
      const res = await apiFetch<{ message: string }>(`/api/auth/users/${id}/reset-password`, {
        method: "PATCH",
        body: JSON.stringify({ newPassword }),
      });
      setFeedback({ type: "ok", text: res.message });
    } catch (err: unknown) {
      setFeedback({
        type: "err",
        text: err instanceof Error ? err.message : "Password reset failed",
      });
    }
  };

  const handleDeleteUser = async (id: number, targetUsername: string) => {
    if (!confirm(`Delete user '${targetUsername}' permanently?`)) return;

    try {
      const res = await apiFetch<{ message: string }>(`/api/auth/users/${id}`, {
        method: "DELETE",
      });
      setFeedback({ type: "ok", text: res.message });
      loadUsers();
    } catch (err: unknown) {
      setFeedback({
        type: "err",
        text: err instanceof Error ? err.message : "Failed to delete user",
      });
    }
  };

  return (
    <div className="space-y-6">
      {feedback && (
        <div
          className={`rounded-lg p-3 text-sm ${
            feedback.type === "ok"
              ? "bg-blue-50 text-blue-800 ring-1 ring-blue-200"
              : "bg-red-50 text-red-700 ring-1 ring-red-200"
          }`}
        >
          {feedback.text}
        </div>
      )}

      {/* Register New User Form */}
      <form
        onSubmit={handleRegister}
        className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200"
      >
        <h2 className="mb-4 text-lg font-semibold text-slate-900">Register New Staff Account</h2>
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-4">
          <input
            type="text"
            placeholder="Username"
            required
            value={username}
            onChange={(e) => setUsername(e.target.value)}
            className="rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-blue-600 focus:outline-none"
          />
          <input
            type="password"
            placeholder="Temporary Password"
            required
            minLength={6}
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            className="rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-blue-600 focus:outline-none"
          />
          <select
            value={role}
            onChange={(e) => setRole(e.target.value as "YARD_MANAGER" | "ADMIN")}
            className="rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-blue-600 focus:outline-none"
          >
            <option value="YARD_MANAGER">Yard Manager</option>
            <option value="ADMIN">Admin</option>
          </select>
          <button
            type="submit"
            disabled={submitting}
            className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-medium text-white hover:bg-blue-700 disabled:opacity-50"
          >
            {submitting ? "Creating..." : "Create User"}
          </button>
        </div>
      </form>

      {/* Registered Users Table */}
      <div className="rounded-xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
        <h2 className="mb-4 text-lg font-semibold text-slate-900">System Users</h2>
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-slate-200 bg-slate-50 text-xs uppercase text-slate-600">
              <tr>
                <th className="px-4 py-3">ID</th>
                <th className="px-4 py-3">Username</th>
                <th className="px-4 py-3">Role</th>
                <th className="px-4 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {users.map((u) => {
                const isSelf = u.username === currentUser?.username;
                return (
                  <tr key={u.id} className="hover:bg-slate-50">
                    <td className="px-4 py-3 text-slate-500">{u.id}</td>
                    <td className="px-4 py-3 font-medium text-slate-900">
                      {u.username}{" "}
                      {isSelf && (
                        <span className="ml-1 rounded bg-blue-100 px-2 py-0.5 text-xs text-blue-700">
                          You
                        </span>
                      )}
                    </td>
                    <td className="px-4 py-3">
                      <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-medium text-slate-700">
                        {u.role}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-right space-x-2">
                      {u.id && (
                        <>
                          <button
                            onClick={() => handleResetPassword(u.id!, u.username)}
                            className="rounded border border-slate-300 px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50"
                          >
                            Reset Password
                          </button>
                          {!isSelf && (
                            <button
                              onClick={() => handleDeleteUser(u.id!, u.username)}
                              className="rounded bg-red-600 px-2.5 py-1 text-xs font-medium text-white hover:bg-red-700"
                            >
                              Delete
                            </button>
                          )}
                        </>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
```