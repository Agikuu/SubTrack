package com.example.subtrack.data

import com.google.firebase.Timestamp

/** Nilai tetap yang dipakai di seluruh aplikasi. */
object Konstanta {
    val KATEGORI = listOf("Hiburan", "Musik", "Produktivitas", "Penyimpanan", "Pendidikan", "Lainnya")

    // dipertahankan agar data lama tetap terbaca
    const val PERIODE_BULANAN = "bulanan"
    const val PERIODE_TAHUNAN = "tahunan"

    const val SATUAN_HARI = "hari"
    const val SATUAN_MINGGU = "minggu"
    const val SATUAN_BULAN = "bulan"
    const val SATUAN_TAHUN = "tahun"
    val SATUAN = listOf(SATUAN_HARI, SATUAN_MINGGU, SATUAN_BULAN, SATUAN_TAHUN)
    val SATUAN_TAMPIL = listOf("Hari", "Minggu", "Bulan", "Tahun")

    const val STATUS_AKTIF = "aktif"
    const val STATUS_TIDAK_AKTIF = "tidak_aktif"
}

/** Satu dokumen di koleksi "subscriptions". */
data class Subscription(
    val id: String = "",
    val userId: String = "",
    val namaLayanan: String = "",
    val kategori: String = "",
    val harga: Long = 0L,
    val periode: String = Konstanta.PERIODE_BULANAN, // hanya untuk data lama
    val durasiJumlah: Long = 0L,                      // 0 = data lama, baca dari periode
    val durasiSatuan: String = "",
    val tanggalPembayaran: Timestamp? = null,         // tanggal awal, tidak pernah bergeser
    val status: String = Konstanta.STATUS_AKTIF,
    val siklusDibayar: Long = 0L,                     // hanya untuk data lama
    val bulanDibayar: Long = 0L,
    val hariDibayar: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)