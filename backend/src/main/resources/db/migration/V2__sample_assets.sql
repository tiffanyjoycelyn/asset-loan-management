-- Data contoh aset. Akun user TIDAK dibuat di sini (lihat DataSeeder) supaya
-- password tidak pernah tersimpan di repository.
INSERT INTO assets (name, asset_code, category, status, created_at, updated_at) VALUES
    ('Laptop Lenovo ThinkPad T14',  'LPT-001', 'LAPTOP',    'AVAILABLE',   NOW(6), NOW(6)),
    ('Laptop Dell Latitude 5440',   'LPT-002', 'LAPTOP',    'AVAILABLE',   NOW(6), NOW(6)),
    ('MacBook Air M2',              'LPT-003', 'LAPTOP',    'AVAILABLE',   NOW(6), NOW(6)),
    ('Proyektor Epson EB-X51',      'PRJ-001', 'PROJECTOR', 'AVAILABLE',   NOW(6), NOW(6)),
    ('Proyektor BenQ MW560',        'PRJ-002', 'PROJECTOR', 'MAINTENANCE', NOW(6), NOW(6)),
    ('Kamera Sony Alpha A6400',     'CAM-001', 'CAMERA',    'AVAILABLE',   NOW(6), NOW(6)),
    ('Kamera Canon EOS M50',        'CAM-002', 'CAMERA',    'AVAILABLE',   NOW(6), NOW(6)),
    ('Monitor LG 27 inci',          'MON-001', 'MONITOR',   'AVAILABLE',   NOW(6), NOW(6)),
    ('Speaker Portable JBL Charge', 'AUD-001', 'AUDIO',     'AVAILABLE',   NOW(6), NOW(6));
