package com.example.subtrack.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.subtrack.data.Payment
import com.example.subtrack.data.SubCalc
import com.example.subtrack.databinding.ItemPaymentBinding

class PaymentAdapter(
    private val onLihatBukti: (Payment) -> Unit
) : RecyclerView.Adapter<PaymentAdapter.VH>() {

    private var data: List<Payment> = emptyList()

    fun submit(list: List<Payment>) {
        data = list
        notifyDataSetChanged()
    }

    class VH(val b: ItemPaymentBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemPaymentBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount(): Int = data.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val p = data[position]
        val tanggalBayar = p.tanggalBayar?.toDate()?.let { SubCalc.tanggal(it) } ?: "Baru saja"
        val untuk = SubCalc.tanggal(p.untukJatuhTempo?.toDate())

        holder.b.tvTanggal.text = "Dibayar $tanggalBayar"
        val durasi = if (p.durasiJumlah > 0) {
            " (${SubCalc.labelDurasi(p.durasiJumlah, p.durasiSatuan)})"
        } else {
            ""
        }
        holder.b.tvDetail.text = listOfNotNull(
            "${SubCalc.rupiah(p.nominal.toDouble())} untuk jatuh tempo $untuk$durasi",
            if (p.catatan.isEmpty()) null else "Catatan: ${p.catatan}"
        ).joinToString(System.lineSeparator())

        holder.b.tvLihatBukti.visibility = if (p.adaFoto) View.VISIBLE else View.GONE
        holder.b.tvLihatBukti.setOnClickListener { onLihatBukti(p) }
    }
}