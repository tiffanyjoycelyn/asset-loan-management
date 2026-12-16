package com.assetloan.asset;

/**
 * Status ketersediaan aset yang diatur admin.
 *
 * <p>"Sedang dipinjam" tidak disimpan sebagai status, melainkan dihitung dari peminjaman
 * berstatus APPROVED. Dengan begitu tidak ada data ganda yang bisa saling bertentangan
 * (misal status DIPINJAM padahal semua peminjaman sudah dikembalikan).
 */
public enum AssetStatus {
    /** Boleh diajukan untuk dipinjam. */
    AVAILABLE,
    /** Sedang diperbaiki / servis: tidak bisa diajukan. */
    MAINTENANCE,
    /** Tidak dipakai lagi (rusak, hilang, dijual): tidak bisa diajukan. */
    RETIRED
}
