import { createAsyncThunk } from "@reduxjs/toolkit";
import api, { getAccessToken } from "@/utils/api";


const getAuthToken = () => {
  const token = getAccessToken();
  if (!token) {
    throw new Error('No JWT token found');
  }
  return token;
};

// Helper function to set auth headers
const getAuthHeaders = () => {
  const token = getAuthToken();
  return {
    'Authorization': `Bearer ${token}`,
    'Content-Type': 'application/json',
  };
};

// 🔹 Create Store Employee
export const createStoreEmployee = createAsyncThunk(
  "employee/createStoreEmployee",
  async ({ employee, storeId, token }, { rejectWithValue }) => {
    try {
      const res = await api.post(`/api/v1/employees/store/${storeId}`, employee, {
        headers: { Authorization: `Bearer ${token}` },
      });
      console.log("createStoreEmployee fulfilled:", res.data);
      return res.data;
    } catch (err) {
      console.error(
        "createStoreEmployee rejected:",
        err.response?.data?.message || "Failed to create store employee"
      );
      return rejectWithValue(
        err.response?.data?.message || "Failed to create store employee"
      );
    }
  }
);

// 🔹 Create Branch Employee
export const createBranchEmployee = createAsyncThunk(
  "employee/createBranchEmployee",
  async ({ employee, branchId, token }, { rejectWithValue }) => {
    try {
      const res = await api.post(`/api/v1/employees/branch/${branchId}`, employee, {
        headers: { Authorization: `Bearer ${token}` },
      });
      console.log("createBranchEmployee fulfilled:", res.data);
      return res.data;
    } catch (err) {
      console.error(
        "createBranchEmployee rejected:",
        err.response?.data?.message || "Failed to create branch employee"
      );
      return rejectWithValue(
        err.response?.data?.message || "Failed to create branch employee"
      );
    }
  }
);

// 🔹 Update Employee
export const updateEmployee = createAsyncThunk(
  "employee/updateEmployee",
  async ({ employeeId, employeeDetails, token }, { rejectWithValue }) => {
    try {
      const res = await api.put(`/api/v1/employees/${employeeId}`, employeeDetails, {
        headers: { Authorization: `Bearer ${token}` },
      });
      console.log("updateEmployee fulfilled:", res.data);
      return res.data;
    } catch (err) {
      console.error(
        "updateEmployee rejected:",
        err.response?.data?.message || "Failed to update employee"
      );
      return rejectWithValue(
        err.response?.data?.message || "Failed to update employee"
      );
    }
  }
);

export const setEmployeeAccess = createAsyncThunk(
  "employee/setEmployeeAccess",
  async ({ employeeId, enabled }, { rejectWithValue }) => {
    try {
      const res = await api.patch(`/api/v1/employees/${employeeId}/access`, { enabled }, {
        headers: getAuthHeaders(),
      });
      return res.data;
    } catch (err) {
      return rejectWithValue(err.response?.data?.message || "Failed to update employee access");
    }
  }
);

export const requestEmployeePasswordReset = createAsyncThunk(
  "employee/requestEmployeePasswordReset",
  async ({ employeeId }, { rejectWithValue }) => {
    try {
      await api.post(`/api/v1/employees/${employeeId}/password-reset`, null, {
        headers: getAuthHeaders(),
      });
      return employeeId;
    } catch (err) {
      return rejectWithValue(err.response?.data?.message || "Failed to send password reset email");
    }
  }
);

// 🔹 Delete Employee
export const deleteEmployee = createAsyncThunk(
  "employee/deleteEmployee",
  async ({ employeeId, token }, { rejectWithValue }) => {
    try {
      await api.delete(`/api/v1/employees/${employeeId}`, {
        headers: { Authorization: `Bearer ${token}` },
      });
      console.log("deleteEmployee fulfilled:", employeeId);
      return employeeId;
    } catch (err) {
      console.error(
        "deleteEmployee rejected:",
        err.response?.data?.message || "Failed to delete employee"
      );
      return rejectWithValue(
        err.response?.data?.message || "Failed to delete employee"
      );
    }
  }
);

// 🔹 Find Employee by ID
export const findEmployeeById = createAsyncThunk(
  "employee/findEmployeeById",
  async ({ employeeId, token }, { rejectWithValue }) => {
    try {
      const res = await api.get(`/api/v1/employees/${employeeId}`, {
        headers: { Authorization: `Bearer ${token}` },
      });
      console.log("findEmployeeById fulfilled:", res.data);
      return res.data;
    } catch (err) {
      console.error(
        "findEmployeeById rejected:",
        err.response?.data?.message || "Employee not found"
      );
      return rejectWithValue(
        err.response?.data?.message || "Employee not found"
      );
    }
  }
);

// 🔹 Find Store Employees
export const findStoreEmployees = createAsyncThunk(
  "employee/findStoreEmployees",
  async ({ storeId, token }, { rejectWithValue }) => {
    try {
      const res = await api.get(`/api/v1/employees/store/${storeId}`, {
        headers: { Authorization: `Bearer ${token}` },
      });
      console.log("findStoreEmployees fulfilled:", res.data);
      return res.data;
    } catch (err) {
      console.error(
        "findStoreEmployees rejected:",
        err.response?.data?.message || "Failed to fetch store employees"
      );
      return rejectWithValue(
        err.response?.data?.message || "Failed to fetch store employees"
      );
    }
  }
);

// 🔹 Find Branch Employees
export const findBranchEmployees = createAsyncThunk(
  "employee/findBranchEmployees",
  async ({ branchId, role }, { rejectWithValue }) => {
    const params = [];
    if(role) params.push(`role=${role}`);
    const query = params.length ? `?${params.join('&')}` : '';

    try {
      const headers=getAuthHeaders();
      const res = await api.get(`/api/v1/employees/branch/${branchId}${query}`, {headers},
      );
      console.log("findBranchEmployees fulfilled:", res.data);
      return res.data;
    } catch (err) {
      console.error(
        "findBranchEmployees rejected:",
        err.response?.data?.message || "Failed to fetch branch employees"
      );
      return rejectWithValue(
        err.response?.data?.message || "Failed to fetch branch employees"
      );
    }
  }
);
