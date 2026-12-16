export const ROLES = {
  ADMIN: 'ADMIN',
  USER: 'USER',
};

export const ROLE_LABELS = {
  ADMIN: 'Admin',
  USER: 'User',
};

export const HOME_PATH = {
  ADMIN: '/admin',
  USER: '/user',
};

export const CATEGORY_LABELS = {
  LAPTOP: 'Laptop',
  PROJECTOR: 'Proyektor',
  CAMERA: 'Kamera',
  MONITOR: 'Monitor',
  AUDIO: 'Audio',
  OTHER: 'Lainnya',
};

export const CATEGORY_OPTIONS = Object.entries(CATEGORY_LABELS).map(([value, label]) => ({ value, label }));

export const ASSET_STATUS = {
  AVAILABLE: { label: 'Tersedia', color: 'green' },
  MAINTENANCE: { label: 'Perbaikan', color: 'orange' },
  RETIRED: { label: 'Tidak Aktif', color: 'default' },
};

export const ASSET_STATUS_OPTIONS = Object.entries(ASSET_STATUS).map(([value, { label }]) => ({ value, label }));

export const LOAN_STATUS = {
  PENDING: { label: 'Menunggu', color: 'gold' },
  APPROVED: { label: 'Disetujui', color: 'green' },
  REJECTED: { label: 'Ditolak', color: 'red' },
  RETURNED: { label: 'Dikembalikan', color: 'blue' },
};

export const LOAN_STATUS_FILTERS = Object.entries(LOAN_STATUS).map(([value, { label }]) => ({ value, text: label }));

// Harus sama dengan aturan di backend (LoanService)
export const LOAN_RULES = {
  maxAdvanceDays: 365,
  maxDurationDays: 90,
  minPurposeLength: 10,
  maxPurposeLength: 500,
};

export const ASSET_CODE_PATTERN = /^[A-Z0-9][A-Z0-9-]{2,29}$/;
