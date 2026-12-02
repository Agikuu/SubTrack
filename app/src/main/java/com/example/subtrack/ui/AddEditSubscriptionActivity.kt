package com.example.subtrack.ui

import android.app.DatePickerDialog
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.subtrack.data.Konstanta
import com.example.subtrack.data.SubCalc
import com.example.subtrack.data.Subscription
import com.example.subtrack.data.SubscriptionRepository
import com.example.subtrack.databinding.ActivityAddEditSubscriptionBinding
import com.google.firebase.Timestamp
import java.util.Calendar

class AddEditSubscriptionActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ID = "extra_id"
    }

    private lateinit var binding: ActivityAddEditSubscriptionBinding
    private var idEdit: String? = null
    private var tanggalDipilih: Calendar? = null
    private var langgananLama: Subscription? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddEditSubscriptionBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.spKategori.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item, Konstanta.KATEGORI
        )

        binding.spSatuan.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item, Konstanta.SATUAN_TAMPIL
        )
        binding.spSatuan.setSelection(Konstanta.SATUAN.indexOf(Konstanta.SATUAN_BULAN))

        idEdit = intent.getStringExtra(EXTRA_ID)
        idEdit?.let { id ->
            binding.tvJudul.text = "Edit Langganan"
            muatDataLama(id)
        }

        binding.btnTanggal.setOnClickListener { tampilkanDatePicker() }
        binding.btnSimpan.setOnClickListener { simpan() }
    }

    private fun muatDataLama(id: String) {
        SubscriptionRepository.ambil(
            id,
            onData = { s ->
                if (s == null) {
                    toast("Data tidak ditemukan")
                    finish()
                } else {
                    isiForm(s)
                }
            },
            onError = { pesan -> toast(pesan) }
        )
    }

    private fun isiForm(s: Subscription) {
        langgananLama = s
        binding.etNama.setText(s.namaLayanan)
        binding.spKategori.setSelection(Konstanta.KATEGORI.indexOf(s.kategori).coerceAtLeast(0))
        binding.etHarga.setText(s.harga.toString())

        binding.etDurasi.setText(SubCalc.durasiJumlah(s).toString())
        binding.spSatuan.setSelection(
            Konstanta.SATUAN.indexOf(SubCalc.durasiSatuan(s)).coerceAtLeast(0)
        )

        // form menampilkan jatuh tempo yang sedang ditunggu, bukan tanggal awal
        SubCalc.jatuhTempoAktif(s)?.let { tgl ->
            tanggalDipilih = Calendar.getInstance().apply { time = tgl }
            binding.btnTanggal.text = SubCalc.tanggal(tgl)
        }

        if (s.status == Konstanta.STATUS_AKTIF) {
            binding.rbAktif.isChecked = true
        } else {
            binding.rbTidakAktif.isChecked = true
        }
    }

    private fun tampilkanDatePicker() {
        val acuan = tanggalDipilih ?: Calendar.getInstance()
        DatePickerDialog(
            this,
            { _, tahun, bulan, hari ->
                val kal = Calendar.getInstance().apply {
                    clear()
                    set(tahun, bulan, hari, 0, 0, 0)
                }
                tanggalDipilih = kal
                binding.btnTanggal.text = SubCalc.tanggal(kal.time)
            },
            acuan.get(Calendar.YEAR),
            acuan.get(Calendar.MONTH),
            acuan.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun simpan() {
        val nama = binding.etNama.text.toString().trim()
        val harga = binding.etHarga.text.toString().trim().toLongOrNull()
        val durasi = binding.etDurasi.text.toString().trim().toLongOrNull()
        binding.tilNama.error = null
        binding.tilHarga.error = null
        binding.tilDurasi.error = null

        var valid = true
        if (nama.isEmpty()) {
            binding.tilNama.error = "Nama layanan wajib diisi"
            valid = false
        }
        if (harga == null || harga <= 0) {
            binding.tilHarga.error = "Harga harus berupa angka lebih dari 0"
            valid = false
        }
        if (durasi == null || durasi < 1 || durasi > 999) {
            binding.tilDurasi.error = "Isi angka 1 sampai 999"
            valid = false
        }
        if (tanggalDipilih == null) {
            toast("Pilih tanggal pembayaran")
            valid = false
        }
        if (!valid) return

        // harga, durasi, dan tanggalDipilih tidak mungkin null di sini karena sudah divalidasi
        val tanggalBaru = Timestamp(tanggalDipilih!!.time)
        val lama = langgananLama
        val tempoLama = lama?.let { SubCalc.jatuhTempoAktif(it) }
        // hanya tanggal yang diganti yang mengulang jadwal; mengubah durasi bawaan tidak menggeser jatuh tempo
        val jadwalBerubah = lama != null && (tempoLama == null || tanggalBaru != Timestamp(tempoLama))
        // jadwal tidak berubah: pertahankan tanggal awal lama supaya hitungan tetap benar
        val tanggalSimpan = if (lama != null && !jadwalBerubah) lama.tanggalPembayaran else tanggalBaru

        val langganan = Subscription(
            namaLayanan = nama,
            kategori = binding.spKategori.selectedItem.toString(),
            harga = harga!!,
            durasiJumlah = durasi!!,
            durasiSatuan = Konstanta.SATUAN[binding.spSatuan.selectedItemPosition],
            tanggalPembayaran = tanggalSimpan,
            status = if (binding.rbAktif.isChecked) {
                Konstanta.STATUS_AKTIF
            } else {
                Konstanta.STATUS_TIDAK_AKTIF
            }
        )

        binding.btnSimpan.isEnabled = false
        val sukses = {
            toast("Tersimpan")
            finish()
        }
        val gagal = { pesan: String ->
            binding.btnSimpan.isEnabled = true
            toast(pesan)
        }

        val id = idEdit
        if (id == null) {
            SubscriptionRepository.tambah(langganan, sukses, gagal)
        } else {
            SubscriptionRepository.perbarui(id, langganan, sukses, gagal, resetSiklus = jadwalBerubah)
        }
    }

    private fun toast(pesan: String) {
        Toast.makeText(this, pesan, Toast.LENGTH_SHORT).show()
    }
}