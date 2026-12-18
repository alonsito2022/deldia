package com.sys4soft.deldia.adapter

import android.content.Context
import android.content.res.ColorStateList
import android.text.Editable
import android.text.TextWatcher
import androidx.core.content.ContextCompat
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import android.widget.*
import androidx.cardview.widget.CardView
import androidx.constraintlayout.widget.Guideline
import androidx.recyclerview.widget.RecyclerView
import com.sys4soft.deldia.R
import com.sys4soft.deldia.models.Product
import com.squareup.picasso.Callback
import com.squareup.picasso.NetworkPolicy
import com.squareup.picasso.Picasso
import com.sys4soft.deldia.utils.applyStockBadgeColor
import com.sys4soft.deldia.utils.toThumbnailUrl
import kotlin.math.roundToInt

class ProductStoreAdapter(
    var dataSet: ArrayList<Product>,
    private val canSelectWholesalePrice: Boolean = false
): RecyclerView.Adapter<ProductStoreAdapter.ViewHolder>() {
    private var context: Context? = null
    private var onQuantityChangeListener: OnQuantityChangeListener? = null
    private var picasso: Picasso

    init {
        // Configurar Picasso con caché
        picasso = Picasso.get()
        picasso.setIndicatorsEnabled(false) // Desactivar indicadores de debug
        setHasStableIds(true)
    }

    interface OnQuantityChangeListener {
        fun onQuantityChanged(id:Int, quantity: String)
        fun onItemClick(id:Int)
    }

    fun setOnQuantityChangeListener(listener: OnQuantityChangeListener) {
        this.onQuantityChangeListener = listener
    }

    // Ver ProductQuotationAdapter.getItemId: sin ID estable, el RecyclerView puede perder el foco
    // del editTextQuantity al redimensionarse la ventana por el teclado (adjustResize).
    override fun getItemId(position: Int): Long {
        return dataSet[position].productID?.toLong() ?: position.toLong()
    }

    fun getFilter(filterDataSet: ArrayList<Product>){
        this.dataSet = filterDataSet
        notifyDataSetChanged()
    }

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView){
        val cardViewProduct: CardView
        val guidelineStockV20: Guideline
        val cardProductPath: ImageView
        val cardProductName: TextView
        val cardProductSize: TextView
        val cardProductCode: TextView
        val cardStock: TextView
        val cardPriceSale: TextView
        val cardSubtotalSale: TextView
        val editTextQuantity: EditText
        val buttonDecreaseQuantity: TextView
        val buttonIncreaseQuantity: TextView
        val layoutPriceTypeToggle: LinearLayout
        val buttonPriceStandard: TextView
        val buttonPriceWholesale: TextView
        val view: View
        init {
            cardViewProduct = itemView.findViewById(R.id.cardViewProduct)
            guidelineStockV20 = itemView.findViewById(R.id.guideline_stock_V20)
            cardProductPath = itemView.findViewById(R.id.cardProductPath)
            cardProductName = itemView.findViewById(R.id.cardProductName)
            cardProductSize = itemView.findViewById(R.id.cardProductSize)
            cardProductCode = itemView.findViewById(R.id.cardProductCode)
            cardStock = itemView.findViewById(R.id.cardStock)
            cardPriceSale = itemView.findViewById(R.id.cardPriceSale)
            editTextQuantity = itemView.findViewById(R.id.editTextQuantity)
            cardSubtotalSale = itemView.findViewById(R.id.cardSubtotalSale)
            buttonDecreaseQuantity = itemView.findViewById(R.id.buttonDecreaseQuantity)
            buttonIncreaseQuantity = itemView.findViewById(R.id.buttonIncreaseQuantity)
            layoutPriceTypeToggle = itemView.findViewById(R.id.layoutPriceTypeToggle)
            buttonPriceStandard = itemView.findViewById(R.id.buttonPriceStandard)
            buttonPriceWholesale = itemView.findViewById(R.id.buttonPriceWholesale)

            buttonPriceStandard.setOnClickListener {
                val position = bindingAdapterPosition
                if (position == RecyclerView.NO_POSITION) return@setOnClickListener
                selectPriceType(dataSet[position], isWholesale = false)
            }

            buttonPriceWholesale.setOnClickListener {
                val position = bindingAdapterPosition
                if (position == RecyclerView.NO_POSITION) return@setOnClickListener
                val item = dataSet[position]
                if (item.priceWholesale <= 0) {
                    Toast.makeText(context, "Este producto no tiene precio mayorista configurado", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                selectPriceType(item, isWholesale = true)
            }

            buttonDecreaseQuantity.setOnClickListener {
                val current = editTextQuantity.text.toString().toIntOrNull() ?: 0
                if (current > 0) editTextQuantity.setText((current - 1).toString())
            }

            buttonIncreaseQuantity.setOnClickListener {
                val position = bindingAdapterPosition
                if (position == RecyclerView.NO_POSITION) return@setOnClickListener
                val current = editTextQuantity.text.toString().toIntOrNull() ?: 0
                if (current < dataSet[position].stock.toInt()) {
                    editTextQuantity.setText((current + 1).toString())
                } else {
                    Toast.makeText(context, "Stock insuficiente", Toast.LENGTH_SHORT).show()
                }
            }

            editTextQuantity.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
                }

                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                }

                override fun afterTextChanged(s: Editable?) {
                    var subtotal = 0.0
                    var quantity = 0
                    val ppk = dataSet[bindingAdapterPosition].productID
                    onQuantityChangeListener?.onQuantityChanged(ppk!!, s.toString())
                    if (s.toString().isNotBlank()){

                        quantity = s.toString().toInt()
                        val price = cardPriceSale.text.toString().toDouble()
                        if (ppk!! >= 0 && !dataSet[bindingAdapterPosition].exceedsStock(quantity)){
                            subtotal = ((price * quantity) * 100.0).roundToInt() / 100.0
                        }
                        else{
                            editTextQuantity.text.clear()
                            Toast.makeText(context, "Stock insuficiente", Toast.LENGTH_SHORT).show()
                        }

                    }
                    cardSubtotalSale.text = subtotal.toString()
                }
            })
            cardProductPath.setOnClickListener {
                val position = bindingAdapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    val ppk = dataSet[bindingAdapterPosition].productID
                    onQuantityChangeListener?.onItemClick(ppk!!)
                }
            }
            view = itemView

        }

        fun selectPriceType(item: Product, isWholesale: Boolean) {
            item.isWholesaleSelected = isWholesale
            item.priceSale = if (isWholesale) item.priceWholesale else item.priceStandard
            cardPriceSale.text = item.priceSale.toString()
            applyPriceTypeStyles(item)
            val quantity = editTextQuantity.text.toString().toIntOrNull() ?: 0
            val subtotal = ((item.priceSale * quantity) * 100.0).roundToInt() / 100.0
            cardSubtotalSale.text = subtotal.toString()
        }

        fun applyPriceTypeStyles(item: Product) {
            val activeColor = ContextCompat.getColor(itemView.context, R.color.primary)
            val inactiveColor = ContextCompat.getColor(itemView.context, android.R.color.darker_gray)
            if (item.isWholesaleSelected) {
                buttonPriceStandard.backgroundTintList = ColorStateList.valueOf(inactiveColor)
                buttonPriceWholesale.backgroundTintList = ColorStateList.valueOf(activeColor)
            } else {
                buttonPriceStandard.backgroundTintList = ColorStateList.valueOf(activeColor)
                buttonPriceWholesale.backgroundTintList = ColorStateList.valueOf(inactiveColor)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_product_store_view, parent, false)
        context = parent.context
        return ViewHolder(view)
    }
    private fun coverPixelToDP(dps: Int): Float {
        val scale: Float = context!!.resources.displayMetrics.density
        return (dps * scale)
    }
    private fun loadImage(imageUrl: String, imageView: ImageView) {
        // Primero intentar cargar desde caché
        picasso.load(imageUrl.toThumbnailUrl())
            .networkPolicy(NetworkPolicy.OFFLINE)
            .placeholder(R.drawable.ic_baseline_reorder_24) // Placeholder mientras carga
            .error(R.drawable.ic_baseline_cancel_24) // Imagen en caso de error
            .into(imageView, object : Callback {
                override fun onSuccess() {
                    // Imagen cargada exitosamente desde caché
                }

                override fun onError(e: Exception) {
                    // Si falla la carga desde caché, intentar desde la red
                    picasso.load(imageUrl.toThumbnailUrl())
                        .placeholder(R.drawable.ic_baseline_reorder_24)
                        .error(R.drawable.ic_baseline_cancel_24)
                        .into(imageView)
                }
            })
    }
    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = dataSet[position]
//        Picasso.get().load(item.productPath.replace(".png", "_thumb_100.png")).into(holder.cardProductPath)
        if(!item.showImage) {
            holder.cardProductPath.visibility = View.GONE
            holder.guidelineStockV20.setGuidelinePercent(0.025f)
            holder.cardProductName.textSize = coverPixelToDP(10)
        }
        else {
            holder.cardProductPath.visibility = View.VISIBLE
            holder.guidelineStockV20.setGuidelinePercent(0.2f)
            holder.cardProductName.textSize = coverPixelToDP(8)
            loadImage(item.productPath, holder.cardProductPath)
        }
        holder.cardViewProduct.startAnimation(AnimationUtils.loadAnimation(holder.itemView.context, R.anim.anim_four))
        holder.cardProductCode.text = item.productCode
        holder.cardProductName.text = item.productSaleName
        holder.cardProductSize.text = item.productSize
        holder.cardStock.text = item.stock.toInt().toString()
        holder.cardStock.applyStockBadgeColor(item.stock)
        if (canSelectWholesalePrice) {
            holder.layoutPriceTypeToggle.visibility = View.VISIBLE
            holder.applyPriceTypeStyles(item)
        } else {
            holder.layoutPriceTypeToggle.visibility = View.GONE
        }
        holder.cardPriceSale.text = item.priceSale.toString()
        holder.editTextQuantity.setText(dataSet[holder.bindingAdapterPosition].quantity.toString())
    }

    override fun getItemCount(): Int {
        return dataSet.size
    }
}