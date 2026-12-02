package com.example.subtrack.data

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Perhitungan biaya dan tanggal. Hasilnya estimasi, bukan tagihan resmi dari penyedia layanan. */
enum class StatusBayar {
    TIDAK_AKTIF,
    TERLAMBAT,
    HARI_INI,
    SEGERA,
    BELUM_JATUH_TEMPO,
    SUDAH_DIBAYAR
}

object SubCalc {

    private val lokalIndonesia = Locale("id", "ID")

    private const val HARI_PER_TAHUN = 365.25
    private const val HARI_PER_BULAN = HARI_PER_TAHUN / 12

    /** Jatuh tempo dalam jarak sekian hari dari sekarang dianggap segera. */
    private const val BATAS_HARI_SEGERA = 7

    /** Pembayaran boleh dicatat paling cepat sekian hari sebelum jatuh tempo. */
    private const val BATAS_HARI_MUKA = 14

    fun aktif(daftar: List<Subscription>): List<Subscription> =
        daftar.filter { it.status == Konstanta.STATUS_AKTIF }

    // ---------- durasi ----------

    /** Jumlah durasi bawaan. Data lama (belum punya durasi) dianggap 1. */
    fun durasiJumlah(s: Subscription): Long = if (s.durasiJumlah > 0) s.durasiJumlah else 1L

    /** Satuan durasi bawaan. Data lama dibaca dari field periode. */
    fun durasiSatuan(s: Subscription): String = when {
        s.durasiSatuan.isNotEmpty() -> s.durasiSatuan
        s.periode == Konstanta.PERIODE_TAHUNAN -> Konstanta.SATUAN_TAHUN
        else -> Konstanta.SATUAN_BULAN
    }

    /** Contoh: (1, bulan) menjadi "bulan", (3, bulan) menjadi "3 bulan". */
    fun labelDurasi(jumlah: Long, satuan: String): String =
        if (jumlah == 1L) satuan else "$jumlah $satuan"

    /** Berapa bulan kalender yang ditambahkan oleh durasi ini. */
    fun bulanDari(satuan: String, jumlah: Long): Long = when (satuan) {
        Konstanta.SATUAN_BULAN -> jumlah
        Konstanta.SATUAN_TAHUN -> jumlah * 12
        else -> 0L
    }

    /** Berapa hari yang ditambahkan oleh durasi ini. */
    fun hariDari(satuan: String, jumlah: Long): Long = when (satuan) {
        Konstanta.SATUAN_HARI -> jumlah
        Konstanta.SATUAN_MINGGU -> jumlah * 7
        else -> 0L
    }

    private fun hariPerSatuan(satuan: String): Double = when (satuan) {
        Konstanta.SATUAN_HARI -> 1.0
        Konstanta.SATUAN_MINGGU -> 7.0
        Konstanta.SATUAN_TAHUN -> HARI_PER_TAHUN
        else -> HARI_PER_BULAN
    }

    private fun hariSatuSiklus(s: Subscription): Double =
        durasiJumlah(s) * hariPerSatuan(durasiSatuan(s))

    // ---------- biaya ----------

    /** Biaya per bulan, dihitung dari harga dibagi panjang durasi. */
    fun biayaBulanan(s: Subscription): Double = s.harga / hariSatuSiklus(s) * HARI_PER_BULAN

    /** Biaya per tahun. */
    fun biayaTahunan(s: Subscription): Double = s.harga / hariSatuSiklus(s) * HARI_PER_TAHUN

    fun totalBulanan(daftar: List<Subscription>): Double =
        aktif(daftar).sumOf { biayaBulanan(it) }

    fun totalTahunan(daftar: List<Subscription>): Double =
        aktif(daftar).sumOf { biayaTahunan(it) }

    // ---------- tanggal ----------

    private fun awalHari(date: Date): Date = Calendar.getInstance().apply {
        time = date
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.time

    /** Selisih hari dari hari ini ke tanggal tujuan. Negatif berarti sudah lewat. */
    fun selisihHari(tujuan: Date): Long {
        val selisihMs = awalHari(tujuan).time - awalHari(Date()).time
        return Math.round(selisihMs / 86_400_000.0)
    }

    /** Dipakai hanya oleh data lama: satu siklus = 1 atau 12 bulan sesuai field periode. */
    private fun langkahBulanLama(s: Subscription): Int =
        if (s.periode == Konstanta.PERIODE_TAHUNAN) 12 else 1

    /**
     * Jatuh tempo yang sedang ditunggu: tanggal awal + bulan terbayar + hari terbayar.
     * Bulan dihitung langsung dari tanggal awal, jadi tanggal 31 tidak bergeser ke 28 untuk seterusnya.
     */
    fun jatuhTempoAktif(s: Subscription): Date? {
        val awal = s.tanggalPembayaran?.toDate() ?: return null
        val totalBulan = s.siklusDibayar * langkahBulanLama(s) + s.bulanDibayar
        return Calendar.getInstance().apply {
            time = awal
            add(Calendar.MONTH, totalBulan.toInt())
            add(Calendar.DAY_OF_MONTH, s.hariDibayar.toInt())
        }.time
    }

    /** Perkiraan jatuh tempo kalau satu pembayaran berdurasi (jumlah, satuan) dicatat sekarang. */
    fun jatuhTempoSetelah(s: Subscription, jumlah: Long, satuan: String): Date? =
        jatuhTempoAktif(
            s.copy(
                bulanDibayar = s.bulanDibayar + bulanDari(satuan, jumlah),
                hariDibayar = s.hariDibayar + hariDari(satuan, jumlah)
            )
        )

    /** True jika langganan ini pernah dicatat pembayarannya (termasuk data lama). */
    fun pernahBayar(s: Subscription): Boolean =
        s.siklusDibayar > 0 || s.bulanDibayar > 0 || s.hariDibayar > 0

    // ---------- status ----------

    fun statusBayar(s: Subscription): StatusBayar {
        if (s.status != Konstanta.STATUS_AKTIF) return StatusBayar.TIDAK_AKTIF
        val tempo = jatuhTempoAktif(s) ?: return StatusBayar.BELUM_JATUH_TEMPO
        val sisa = selisihHari(tempo)
        return when {
            sisa < 0 -> StatusBayar.TERLAMBAT
            sisa == 0L -> StatusBayar.HARI_INI
            sisa <= BATAS_HARI_SEGERA -> StatusBayar.SEGERA
            pernahBayar(s) -> StatusBayar.SUDAH_DIBAYAR
            else -> StatusBayar.BELUM_JATUH_TEMPO
        }
    }

    /** Teks status untuk ditampilkan. Kosong untuk langganan yang tidak aktif. */
    fun teksStatusBayar(s: Subscription): String {
        val tempo = jatuhTempoAktif(s) ?: return ""
        val sisa = selisihHari(tempo)
        return when (statusBayar(s)) {
            StatusBayar.TIDAK_AKTIF -> ""
            StatusBayar.TERLAMBAT -> "Terlambat ${-sisa} hari"
            StatusBayar.HARI_INI -> "Jatuh tempo hari ini"
            StatusBayar.SEGERA -> "Jatuh tempo $sisa hari lagi"
            StatusBayar.BELUM_JATUH_TEMPO -> "Belum jatuh tempo"
            StatusBayar.SUDAH_DIBAYAR -> "Periode ini sudah dibayar"
        }
    }

    /** Pembayaran hanya bisa dicatat untuk langganan aktif yang jatuh temponya sudah lewat atau tinggal 14 hari lagi. */
    fun bisaDicatat(s: Subscription): Boolean {
        if (s.status != Konstanta.STATUS_AKTIF) return false
        val tempo = jatuhTempoAktif(s) ?: return false
        return selisihHari(tempo) <= BATAS_HARI_MUKA
    }

    // ---------- format ----------

    fun rupiah(nilai: Double): String {
        val format = NumberFormat.getCurrencyInstance(lokalIndonesia)
        format.maximumFractionDigits = 0
        return format.format(nilai)
    }

    fun tanggal(date: Date?): String {
        if (date == null) return "-"
        return SimpleDateFormat("dd MMM yyyy", lokalIndonesia).format(date)
    }
}