package com.sys4soft.deldia.adapter

import android.app.Activity
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.sys4soft.deldia.R
import com.sys4soft.deldia.models.BluetoothDeviceInfo

class BluetoothDeviceAdapter(
    private val mContext: Context,
    private val devices: List<BluetoothDeviceInfo>,
    private val mListener: OnItemClickListener?
) : ArrayAdapter<BluetoothDeviceInfo>(mContext, R.layout.item_bluetooth_device, devices) {

    interface OnItemClickListener {
        fun onItemClick(device: BluetoothDeviceInfo)
    }

    override fun getCount(): Int = devices.size
    override fun getItem(position: Int): BluetoothDeviceInfo = devices[position]

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        var view = convertView
        if (view == null) {
            val inflater = (mContext as Activity).layoutInflater
            view = inflater.inflate(R.layout.item_bluetooth_device, parent, false)
        }
        val device = devices[position]

        val textViewName = view!!.findViewById<TextView>(R.id.textViewDeviceName)
        val textViewAddress = view.findViewById<TextView>(R.id.textViewDeviceAddress)
        val textViewStatus = view.findViewById<TextView>(R.id.textViewDeviceStatus)
        val imageViewCheck = view.findViewById<ImageView>(R.id.imageViewSelectedCheck)
        val layoutDeviceRow = view.findViewById<View>(R.id.layoutDeviceRow)

        textViewName.text = device.name
        textViewAddress.text = device.address

        when {
            device.isConnectedNow -> {
                textViewStatus.visibility = View.VISIBLE
                textViewStatus.text = "CONECTADO"
                tintChip(textViewStatus, R.color.success)
            }
            device.isSavedPrinter -> {
                textViewStatus.visibility = View.VISIBLE
                textViewStatus.text = "GUARDADO"
                tintChip(textViewStatus, R.color.warning)
            }
            else -> {
                textViewStatus.visibility = View.GONE
            }
        }

        imageViewCheck.visibility = if (device.isSavedPrinter) View.VISIBLE else View.GONE
        layoutDeviceRow.setBackgroundColor(
            ContextCompat.getColor(mContext, if (device.isSavedPrinter) R.color.primary_light else R.color.white)
        )

        view.setOnClickListener {
            mListener?.onItemClick(device)
        }

        return view
    }

    // Cada fila comparte el mismo drawable de recurso si no se hace mutate(); sin eso, tintar
    // una fila cambiaría el color de todas las demás que usan el mismo drawable en caché.
    private fun tintChip(textView: TextView, colorRes: Int) {
        val background = textView.background?.mutate()
        if (background is GradientDrawable) {
            background.setColor(ContextCompat.getColor(mContext, colorRes))
            textView.background = background
        }
    }
}
