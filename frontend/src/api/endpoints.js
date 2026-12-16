import { http } from './client.js';

const id = (value) => encodeURIComponent(String(value));

export const authApi = {
  me: () => http.get('/api/auth/me', { skipAuthRedirect: true }),
  login: (username, password) => http.post('/api/auth/login', { username, password }, { skipAuthRedirect: true }),
  logout: () => http.post('/api/auth/logout', undefined, { skipAuthRedirect: true }),
};

export const adminApi = {
  listAssets: () => http.get('/api/admin/assets'),
  createAsset: (payload) => http.post('/api/admin/assets', payload),
  updateAsset: (assetId, payload) => http.put(`/api/admin/assets/${id(assetId)}`, payload),
  deleteAsset: (assetId) => http.delete(`/api/admin/assets/${id(assetId)}`),
  listLoans: () => http.get('/api/admin/loans'),
  approveLoan: (loanId, note) => http.post(`/api/admin/loans/${id(loanId)}/approve`, { note }),
  rejectLoan: (loanId, note) => http.post(`/api/admin/loans/${id(loanId)}/reject`, { note }),
  markReturned: (loanId) => http.post(`/api/admin/loans/${id(loanId)}/return`),
};

export const userApi = {
  listAvailableAssets: () => http.get('/api/user/assets'),
  listMyLoans: () => http.get('/api/user/loans'),
  createLoan: (payload) => http.post('/api/user/loans', payload),
};
