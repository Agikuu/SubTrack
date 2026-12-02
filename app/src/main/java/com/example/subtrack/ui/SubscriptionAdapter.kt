package com.example.subtrack.ui

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.subtrack.R
import com.example.subtrack.data.Konstanta
import com.example.subtrack.data.StatusBayar
import com.example.subtrack.data.SubCalc
import com.example.subtrack.data.Subscription
import com.example.subtrack.databinding.ItemSubscriptionBinding

/** Warna avatar mengikuti kategori. */
private fun warnaKategori(kategori: String): Int = Color.parseColor(
    when (kategori) {
        "Hiburan" -> "#EF4444"
        "Musik" -> "#10B981"
        "Produktivitas" -> "#3B82F6"
        "Penyimpanan" -> "#F59E0B"
        "Pendidikan" -> "#8B5CF6"
        else -> "#6B7280"
    }
)

/** Teks label status beserta warna latar dan teksnya. */
private fun gayaStatus(status: StatusBayar, sisa: Long): Triple<String, Int, Int> = when (status) {
    StatusBayar.TIDAK_AKTIF ->
        Triple("Tidak aktif", R.color.chip_netral_bg, R.color.chip_netral_fg)
    StatusBayar.TERLAMBAT ->
        Triple("Terlambat ${-sisa} hari", R.color.chip_bahaya_bg, R.color.chip_bahaya_fg)
    StatusBayar.HARI_INI ->
        Triple("Hari ini", R.color.chip_peringatan_bg, R.color.chip_peringatan_fg)
    StatusBayar.SEGERA ->
        Triple("$sisa hari lagi", R.color.chip_peringatan_bg, R.color.chip_peringatan_fg)
    StatusBayar.BELUM_JATUH_TEMPO ->
        Triple("Aktif", R.color.chip_info_bg, R.color.chip_info_fg)
    StatusBayar.SUDAH_DIBAYAR ->
        Triple("Sudah dibayar", R.color.chip_sukses_bg, R.color.chip_sukses_fg)
}

class SubscriptionAdapter(
    private val onClick: (Subscription) -> Unit
) : RecyclerView.Adapter<SubscriptionAdapter.VH>() {

    private var data: List<Subscription> = emptyList()

    fun submit(list: List<Subscription>) {
        data = list
        notifyDataSetChanged()
    }

    class VH(val b: ItemSubscriptionBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemSubscriptionBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount(): Int = data.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val s = data[position]
        val ctx = holder.itemView.context
        val satuan = SubCalc.labelDurasi(SubCalc.durasiJumlah(s), SubCalc.durasiSatuan(s))
        val tempo = SubCalc.jatuhTempoAktif(s)

        holder.b.tvNama.text = s.namaLayanan
        holder.b.tvKategori.text = s.kategori
        holder.b.tvHarga.text = "${SubCalc.rupiah(s.harga.toDouble())} / $satuan"
        holder.b.tvJatuhTempo.text = "Jatuh tempo: ${SubCalc.tanggal(tempo)}"

        holder.b.tvAvatar.text = s.namaLayanan.trim().take(1).uppercase()
        holder.b.tvAvatar.backgroundTintList = ColorStateList.valueOf(warnaKategori(s.kategori))

        val sisa = tempo?.let { SubCalc.selisihHari(it) } ?: 0L
        val (teks, warnaBg, warnaFg) = gayaStatus(SubCalc.statusBayar(s), sisa)
        holder.b.tvStatus.text = teks
        holder.b.tvStatus.setTextColor(ContextCompat.getColor(ctx, warnaFg))
        holder.b.tvStatus.backgroundTintList =
            ColorStateList.valueOf(ContextCompat.getColor(ctx, warnaBg))

        // langganan tidak aktif dibuat agak pudar
        holder.itemView.alpha = if (s.status == Konstanta.STATUS_AKTIF) 1f else 0.6f
        holder.itemView.setOnClickListener { onClick(s) }
    }
}