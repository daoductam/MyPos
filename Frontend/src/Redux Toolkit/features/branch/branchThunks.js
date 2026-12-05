import { createAsyncThunk } from '@reduxjs/toolkit';
import api, { getAccessToken } from '@/utils/api';

// 🔹 Create Branch
export const createBranch = createAsyncThunk('branch/create', async ({ dto, jwt }, { rejectWithValue }) => {
  try {
    const res = await api.post('/api/v1/branches', dto, {
      headers: { Authorization: `Bearer ${jwt || getAccessToken()}` },
    });
    console.log('Create branch success:', res.data);
    return res.data;
  } catch (err) {
    console.error('Create branch error:', err);
    return rejectWithValue(err.response?.data?.message || 'Create branch failed');
  }
});

// 🔹 Get Branch by ID
export const getBranchById = createAsyncThunk('branch/getById', async ({ id, jwt }, { rejectWithValue }) => {
  try {
    const res = await api.get(`/api/v1/branches/${id}`, {
      headers: { Authorization: `Bearer ${jwt || getAccessToken()}` },
    });
    console.log('Get branch by ID success:', res.data);
    return res.data;
  } catch (err) {
    console.error('Get branch by ID error:', err);
    return rejectWithValue(err.response?.data?.message || 'Branch not found');
  }
});

// 🔹 Get All Branches by Store
export const getAllBranchesByStore = createAsyncThunk('branch/getAllByStore', async ({ storeId, jwt }, { rejectWithValue }) => {
  try {
    const res = await api.get(`/api/v1/branches/store/${storeId}`, {
      headers: { Authorization: `Bearer ${jwt || getAccessToken()}` },
    });
    console.log('Get all branches by store success:', res.data);
    return res.data;
  } catch (err) {
    console.error('Get all branches by store error:', err);
    return rejectWithValue(err.response?.data?.message || 'Failed to fetch branches');
  }
});

// 🔹 Update Branch
export const updateBranch = createAsyncThunk('branch/update', async ({ id, dto, jwt }, { rejectWithValue }) => {
  try {
    const res = await api.put(`/api/v1/branches/${id}`, dto, {
      headers: { Authorization: `Bearer ${jwt || getAccessToken()}` },
    });
    console.log('Update branch success:', res.data);
    return res.data;
  } catch (err) {
    console.error('Update branch error:', err);
    return rejectWithValue(err.response?.data?.message || 'Update failed');
  }
});

// 🔹 Delete Branch
export const deleteBranch = createAsyncThunk('branch/delete', async ({ id, jwt }, { rejectWithValue }) => {
  try {
    await api.delete(`/api/v1/branches/${id}`, {
      headers: { Authorization: `Bearer ${jwt || getAccessToken()}` },
    });
    console.log('Delete branch success:', id);
    return id;
  } catch (err) {
    console.error('Delete branch error:', err);
    return rejectWithValue(err.response?.data?.message || 'Delete failed');
  }
});

// 🔹 Get Deleted Branches
export const getDeletedBranches = createAsyncThunk('branch/getDeleted', async ({ storeId, jwt }, { rejectWithValue }) => {
  try {
    const res = await api.get(`/api/v1/branches/store/${storeId}/trash`, {
      headers: { Authorization: `Bearer ${jwt}` },
    });
    return res.data;
  } catch (err) {
    return rejectWithValue(err.response?.data?.message || 'Failed to fetch deleted branches');
  }
});

// 🔹 Restore Branch
export const restoreBranch = createAsyncThunk('branch/restore', async ({ id, jwt }, { rejectWithValue }) => {
  try {
    await api.patch(`/api/v1/branches/restore/${id}`, {}, {
      headers: { Authorization: `Bearer ${jwt}` },
    });
    return id;
  } catch (err) {
    return rejectWithValue(err.response?.data?.message || 'Failed to restore branch');
  }
});


