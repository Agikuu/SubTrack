package com.example.subtrack.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.subtrack.data.FotoBukti
import com.example.subtrack.data.Konstanta
import com.example.subtrack.data.Payment
import com.example.subtrack.data.PaymentRepository
import com.example.subtrack.data.SubCalc
import com.example.subtrack.data.Subscription
import com.example.subtrack.data.SubscriptionRepository
import com.example.subtrack.databinding.ActivitySubscriptionDetailBinding
import com.example.subtrack.databinding.DialogCatatPembayaranBinding
import com.google.firebase.firestore.ListenerRegistration

class SubscriptionDetailActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ID = "extra_id"
    }

    private lateinit var binding: ActivitySubscriptionDetailBinding
    private var id: String = ""
    private var listener: ListenerRegistration? = null
    private var listenerRiwayat: ListenerRegistration? = null
    private var langgananSaatIni: Subscription? = null
    private var dialogBinding: DialogCatatPembayaranBinding? = null
    private var fotoBase64: String? = null

    private val adapterRiwayat = PaymentAdapter { p ->
        PaymentRepository.ambilFoto(
            p.id,
            onData = { base64 -> tampilkanFoto(base64) },
            onError = { pesan -> toast(pesan) }
        )
    }

    private val pilihFoto = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) prosesFoto(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySubscriptionDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val idDariIntent = intent.getStringExtra(EXTRA_ID)
        if (idDariIntent == null) {
            finish()
            return
        }
        id = idDariIntent

        binding.btnEdit.setOnClickListener {
            startActivity(
                Intent(this, AddEditSubscriptionActivity::class.java)
                    .putExtra(AddEditSubscriptionActivity.EXTRA_ID, id)
            )
        }
        binding.btnHapus.setOnClickListener { konfirmasiHapus() }
        binding.btnCatatBayar.setOnClickListener { dialogCatatBayar() }
        binding.rvRiwayat.layoutManager = LinearLayoutManager(this)
        binding.rvRiwayat.adapter = adapterRiwayat
    }

    override fun onStart() {
        super.onStart()
        listener = SubscriptionRepository.dengarkanSatu(
            id,
            onData = { s -> if (s == null) finish() else tampilkan(s) },
            onError = { pesan -> toast(pesan) }
        )
        listenerRiwayat = PaymentRepository.dengarkanRiwayat(
            id,
            onData = { daftar -> tampilkanRiwayat(daftar) },
            onError = { pesan -> toast(pesan) }
        )
    }

    override fun onStop() {
        super.onStop()
        listener?.remove()
        listener = null
        listenerRiwayat?.remove()
        listenerRiwayat = null
    }

    private fun tampilkan(s: Subscription) {
        langgananSaatIni = s
        val satuan = if (s.periode == Konstanta.PERIODE_TAHUNAN) "tahun" else "bulan"
        val status = if (s.status == Konstanta.STATUS_AKTIF) "Aktif" else "Tidak aktif"

        binding.tvNama.text = s.namaLayanan
        binding.tvInfo.text = listOf(
            "Kategori: ${s.kategori}",
            "Harga: ${SubCalc.rupiah(s.harga.toDouble())} / $satuan",
            "Jatuh tempo: ${SubCalc.tanggal(SubCalc.jatuhTempoAktif(s))}",
            "Status pembayaran: ${SubCalc.teksStatusBayar(s).ifEmpty { "-" }}",
            "Status: $status",
            "Dibuat: ${SubCalc.tanggal(s.createdAt?.toDate())}",
            "Diperbarui: ${SubCalc.tanggal(s.updatedAt?.toDate())}"
        ).joinToString(System.lineSeparator())

        binding.btnCatatBayar.isEnabled = SubCalc.bisaDicatat(s)
        binding.btnCatatBayar.text = when {
            s.status != Konstanta.STATUS_AKTIF -> "Langganan tidak aktif"
            SubCalc.bisaDicatat(s) -> "Catat Pembayaran"
            s.siklusDibayar > 0 -> "Periode ini sudah dibayar"
            else -> "Belum waktunya dibayar"
        }
    }

    private fun konfirmasiHapus() {
        AlertDialog.Builder(this)
            .setTitle("Hapus langganan?")
            .setMessage("Data langganan ini akan dihapus permanen.")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Hapus") { _, _ ->
                SubscriptionRepository.hapus(
                    id,
                    onSukses = {
                        toast("Langganan dihapus")
                        finish()
                    },
                    onGagal = { pesan -> toast(pesan) }
                )
            }
            .show()
    }

    private fun dialogCatatBayar() {
        val s = langgananSaatIni ?: return
        if (!SubCalc.bisaDicatat(s)) {
            toast("Periode ini sudah dibayar")
            return
        }
        val tempo = SubCalc.jatuhTempoAktif(s) ?: return
        val tempoBerikutnya = SubCalc.jatuhTempoAktif(s.copy(siklusDibayar = s.siklusDibayar + 1))

        fotoBase64 = null
        val form = DialogCatatPembayaranBinding.inflate(layoutInflater)
        dialogBinding = form
        form.tvRingkasan.text = listOf(
            "Nominal: ${SubCalc.rupiah(s.harga.toDouble())}",
            "Untuk jatuh tempo: ${SubCalc.tanggal(tempo)}",
            "Setelah dicatat, jatuh tempo berikutnya: ${SubCalc.tanggal(tempoBerikutnya)}"
        ).joinToString(System.lineSeparator())
        form.btnPilihFoto.setOnClickListener { pilihFoto.launch("image/*") }

        AlertDialog.Builder(this)
            .setTitle("Catat pembayaran")
            .setView(form.root)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Simpan") { _, _ ->
                binding.btnCatatBayar.isEnabled = false
                PaymentRepository.catat(
                    langganan = s,
                    untukJatuhTempo = tempo,
                    catatan = form.etCatatan.text.toString().trim(),
                    fotoBase64 = fotoBase64,
                    onSukses = { toast("Pembayaran dicatat") },
                    onGagal = { pesan ->
                        binding.btnCatatBayar.isEnabled = true
                        toast(pesan)
                    }
                )
            }
            .setOnDismissListener { dialogBinding = null }
            .show()
    }

    /** Dipanggil setelah pengguna memilih gambar. Gambar diperkecil lalu ditampilkan sebagai pratinjau. */
    private fun prosesFoto(uri: Uri) {
        val hasil = FotoBukti.ubahKeBase64(this, uri)
        if (hasil == null) {
            toast("Gambar tidak dapat dibaca")
            return
        }
        if (hasil.length > FotoBukti.BATAS_PANJANG_TEKS) {
            toast("Gambar terlalu besar, pilih gambar lain")
            return
        }
        fotoBase64 = hasil
        val form = dialogBinding ?: return
        form.ivPreview.setImageBitmap(FotoBukti.ubahKeBitmap(hasil))
        form.ivPreview.visibility = View.VISIBLE
        form.btnPilihFoto.text = "Ganti foto bukti"
    }

    private fun tampilkanRiwayat(daftar: List<Payment>) {
        adapterRiwayat.submit(daftar)
        binding.tvRiwayatKosong.visibility = if (daftar.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun tampilkanFoto(base64: String?) {
        val bitmap = base64?.let { FotoBukti.ubahKeBitmap(it) }
        if (bitmap == null) {
            toast("Foto tidak dapat ditampilkan")
            return
        }
        val gambar = ImageView(this).apply {
            setImageBitmap(bitmap)
            adjustViewBounds = true
            setPadding(24, 24, 24, 24)
        }
        AlertDialog.Builder(this)
            .setTitle("Bukti pembayaran")
            .setView(gambar)
            .setPositiveButton("Tutup", null)
            .show()
    }

    private fun toast(pesan: String) {
        Toast.makeText(this, pesan, Toast.LENGTH_SHORT).show()
    }
}