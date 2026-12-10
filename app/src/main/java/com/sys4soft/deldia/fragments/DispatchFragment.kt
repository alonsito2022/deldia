package com.sys4soft.deldia.fragments

import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.sys4soft.deldia.R
import com.sys4soft.deldia.adapter.ProductStoreAdapter
import com.sys4soft.deldia.localdatabase.Preference
import com.sys4soft.deldia.models.Operation
import com.sys4soft.deldia.models.Person
import com.sys4soft.deldia.models.Product
import com.sys4soft.deldia.models.Warehouse
import com.sys4soft.deldia.retrofit.UserApiService
import com.sys4soft.deldia.utils.addKeyboardVisibilityListener
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.textfield.TextInputEditText
import com.google.gson.Gson
import com.squareup.picasso.Picasso
import io.reactivex.android.schedulers.AndroidSchedulers
import io.reactivex.schedulers.Schedulers
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.util.ArrayList

class DispatchFragment : Fragment() {

    companion object {
        private const val ALL_BRANDS_FILTER = "Todas las marcas"
    }

    private lateinit var textViewClientNames: TextView
    private lateinit var autoCompleteDocumentType: AutoCompleteTextView
    private lateinit var autoCompletePhysicalDistribution: AutoCompleteTextView

    private lateinit var searchViewProduct: SearchView
    private lateinit var spinnerBrandFilter: Spinner
    private lateinit var recyclerViewProductStore: RecyclerView
    private lateinit var productStoreAdapter: ProductStoreAdapter
    private lateinit var fabSummary: FloatingActionButton

    private lateinit var textViewTotal: TextView
    private lateinit var textViewItems: TextView
    private lateinit var textViewSubtotal: TextView
    private lateinit var textViewTotalFree: TextView

    private lateinit var textViewDialogTotal: TextView
    private lateinit var textViewDialogItems: TextView
    private lateinit var textViewDialogSubtotal: TextView
    private lateinit var textViewDialogTotalFree: TextView
    private lateinit var editTextMethodPrice: TextInputEditText
    private lateinit var switchShowImages: Switch
    private lateinit var refreshLayout: SwipeRefreshLayout
    private lateinit var buttonRefresh: Button

    private var globalContext: Context? = null

    private var warehouse: Warehouse = Warehouse()
    private var person: Person = Person()
    private var operation: Operation = Operation()
    private var list = arrayListOf<Product>()

    lateinit var preference: Preference
    private var paymentMethodList: MutableMap<String, Double> = mutableMapOf()

    private lateinit var layoutPaymentList: LinearLayout
    private lateinit var layoutListItem: LinearLayout
    private lateinit var loadingLayout: FrameLayout
    private lateinit var loadingProductsLayout: FrameLayout
    private var hasLoadedProducts = false
    private lateinit var currentDialog: AlertDialog
    private lateinit var dialogClose: Button
//    private lateinit var dialogUpdate: Button
    private lateinit var dialogTerminate: Button
    private var isProcessing = false

    private lateinit var bottomBar: View
    private var rootView: View? = null
    private var keyboardVisibilityListener: ViewTreeObserver.OnGlobalLayoutListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        globalContext = this.activity

        val bundle = arguments
        
        // Restaurar estado guardado si existe
        savedInstanceState?.let { savedState ->
            restoreDispatchState(savedState)
        } ?: run {
            // Inicializar datos básicos desde bundle si no hay estado guardado
            operation.userID = bundle!!.getInt("userID")
            operation.operationID = bundle.getInt("operationID")

            preference = Preference(globalContext)
            // Al confirmar una preventa, el backend (terminate_quotation) descuenta siempre del
            // almacén central, no del almacén de autoventa de la ruta. El stock que se valida aquí
            // debe salir de ese mismo almacén: con el de autoventa (vehicleID) la app bloqueaba con
            // "Stock insuficiente" preventas que el backend sí podía atender.
            warehouse.warehouseID = 3  // almacén central
            warehouse.warehouseName = "A-1 Almacen Central"
            loadOperation(operation)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        saveDispatchState(outState)
    }

    // adjustResize (configurado a nivel de Activity) hace que la ventana se redimensione al
    // aparecer el teclado; eso obliga al RecyclerView a recalcular su layout y, en el proceso,
    // la fila enfocada pierde el foco (confirmado con logs en QuotationFragment: el foco pasa
    // a null, no a otra vista). adjustPan evita ese resize: el teclado se superpone en vez de
    // achicar el contenido.
    override fun onResume() {
        super.onResume()
        activity?.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN)
    }

    override fun onPause() {
        activity?.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        super.onPause()
    }

    override fun onDestroyView() {
        keyboardVisibilityListener?.let { listener ->
            rootView?.viewTreeObserver?.removeOnGlobalLayoutListener(listener)
        }
        keyboardVisibilityListener = null
        rootView = null
        super.onDestroyView()
    }

    private fun saveDispatchState(outState: Bundle) {
        try {
            // Guardar datos básicos
            outState.putInt("userID", operation.userID)
            outState.putInt("operationID", operation.operationID)
            outState.putInt("warehouseID", warehouse.warehouseID)
            outState.putString("warehouseName", warehouse.warehouseName)
            
            // Guardar datos de la operación
            outState.putString("operationDate", operation.operationDate)
            outState.putString("documentNumber", operation.documentNumber)
            outState.putDouble("total", operation.total)
            outState.putDouble("totalReturned", operation.totalReturned)
            outState.putDouble("totalCharged", operation.totalCharged)
            outState.putString("numberToCurrency", operation.numberToCurrency)
            
            // Guardar lista de productos
            val gson = Gson()
            val productsJson = gson.toJson(list)
            outState.putString("dispatchProducts", productsJson)
            
            Log.d("DispatchFragment", "Estado de despacho guardado: ${list.size} productos")
        } catch (e: Exception) {
            Log.e("DispatchFragment", "Error al guardar estado: ${e.message}")
        }
    }

    private fun restoreDispatchState(savedState: Bundle) {
        try {
            // Restaurar datos básicos
            operation.userID = savedState.getInt("userID")
            operation.operationID = savedState.getInt("operationID")
            warehouse.warehouseID = savedState.getInt("warehouseID")
            warehouse.warehouseName = savedState.getString("warehouseName", "")
            
            // Restaurar datos de la operación
            operation.operationDate = savedState.getString("operationDate", "")
            operation.documentNumber = savedState.getString("documentNumber", "")
            operation.total = savedState.getDouble("total")
            operation.totalReturned = savedState.getDouble("totalReturned")
            operation.totalCharged = savedState.getDouble("totalCharged")
            operation.numberToCurrency = savedState.getString("numberToCurrency", "")
            
            // Restaurar lista de productos
            val productsJson = savedState.getString("dispatchProducts", "")
            if (productsJson.isNotEmpty()) {
                val gson = Gson()
                val restoredProducts = gson.fromJson(productsJson, Array<Product>::class.java).toList()
                list.clear()
                list.addAll(restoredProducts)
                
                Log.d("DispatchFragment", "Estado de despacho restaurado: ${list.size} productos")
            }
        } catch (e: Exception) {
            Log.e("DispatchFragment", "Error al restaurar estado: ${e.message}")
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // Inflate the layout for this fragment
        return inflater.inflate(R.layout.fragment_dispatch, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        rootView = view
        bottomBar = view.findViewById(R.id.bottomBar)
        // Ocultar la barra inferior de totales mientras el teclado está visible,
        // para que la fila que se está editando en la lista no quede tapada.
        // El cambio de visibilidad se posterga al siguiente frame (post) para que no compita
        // con el propio resize de la ventana que dispara el teclado al aparecer/desaparecer;
        // hacerlo en el mismo layout pass es lo que provocaba que el teclado se autoocultara.
        keyboardVisibilityListener = view.addKeyboardVisibilityListener { isKeyboardVisible ->
            view.post {
                bottomBar.visibility = if (isKeyboardVisible) View.GONE else View.VISIBLE
            }
        }

        buttonRefresh = view.findViewById(R.id.buttonRefresh)
        buttonRefresh.setOnClickListener {
            loadingProductsLayout.visibility = View.VISIBLE
            loadOperation(operation)

        }
        switchShowImages = view.findViewById(R.id.switchShowImages)
        switchShowImages.setOnCheckedChangeListener { _, isChecked ->
            list.forEach { item ->item.showImage=isChecked}
            recyclerViewProductStore.adapter?.notifyDataSetChanged()
        }

        textViewClientNames = view.findViewById(R.id.textViewClientNames)

        recyclerViewProductStore = view.findViewById(R.id.recyclerViewProductStore)
        recyclerViewProductStore.layoutManager = LinearLayoutManager(globalContext)
        recyclerViewProductStore.setHasFixedSize(true)
        loadingProductsLayout = view.findViewById(R.id.loadingProductsLayout)
        // Si la lista ya viene poblada (restaurada), no hay nada que esperar.
        if (list.isNotEmpty()) hasLoadedProducts = true
        loadingProductsLayout.visibility = if (hasLoadedProducts) View.GONE else View.VISIBLE

        val userRoleName = preference.getData("userRoleName")
        val canSelectWholesalePrice = userRoleName.equals("PREVENTISTA_MAYORISTA", ignoreCase = true) ||
                userRoleName.equals("REPARTIDOR", ignoreCase = true)
        productStoreAdapter = ProductStoreAdapter(list, canSelectWholesalePrice)

        productStoreAdapter.setOnQuantityChangeListener(object : ProductStoreAdapter.OnQuantityChangeListener{

            override fun onQuantityChanged(id: Int, quantity: String) {
                val pos = list.indexOfFirst { it.productID == id }

                if (pos != -1) {
                    var newSubtotal = 0.0
                    var newQuantity = 0
                    val product = list[pos]
                    if(quantity.isNotBlank()){
                        if(quantity.toInt() <= product.stock) {
                            newQuantity = quantity.toInt()
                            newSubtotal = quantity.toInt() * product.priceSale
                        }
                    }
                    product.quantity = newQuantity
                    product.subtotal = newSubtotal
                    updateTotal()
                }
            }

            override fun onItemClick(id: Int) {
                val pos = list.indexOfFirst { it.productID == id }
                openModal(list[pos])
            }
        })

        recyclerViewProductStore.adapter= productStoreAdapter

        textViewTotal = view.findViewById(R.id.textViewTotal)
        textViewItems = view.findViewById(R.id.textViewItems)
        textViewSubtotal = view.findViewById(R.id.textViewSubtotal)
        textViewTotalFree = view.findViewById(R.id.textViewTotalFree)
        searchViewProduct = view.findViewById(R.id.searchViewProduct)
        searchViewProduct.setOnQueryTextListener(object : SearchView.OnQueryTextListener{
            override fun onQueryTextSubmit(query: String?): Boolean {
                //                searchViewProduct.clearFocus()
                return false
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                applyFilters()
                return true
            }
        })

        spinnerBrandFilter = view.findViewById(R.id.spinnerBrandFilter)
        spinnerBrandFilter.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                applyFilters()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        setupBrandFilter()

        fabSummary = view.findViewById(R.id.fabSummary)
        fabSummary.setOnClickListener {
            addInfo()
            updateTotal()
            updatePaymentMethodTotal()

            //sendApiDispatch()

        }

    }
    private fun loadPhysicalDistribution(){
        val listPhysicalDistribution = listOf("TIRAS", "SUELTAS", "NO APLICA")
        val adapter = ArrayAdapter(
            globalContext!!,
            android.R.layout.simple_spinner_dropdown_item,
            listPhysicalDistribution
        )
        autoCompletePhysicalDistribution.keyListener = null
        autoCompletePhysicalDistribution.setAdapter(adapter)

        when(operation.physicalDistribution){
            "01"->
                autoCompletePhysicalDistribution.setText(autoCompletePhysicalDistribution.adapter.getItem(listPhysicalDistribution.indexOf("TIRAS")).toString(),false)
            "02"->
                autoCompletePhysicalDistribution.setText(autoCompletePhysicalDistribution.adapter.getItem(listPhysicalDistribution.indexOf("SUELTAS")).toString(),false)
            "NA"->
                autoCompletePhysicalDistribution.setText(autoCompletePhysicalDistribution.adapter.getItem(listPhysicalDistribution.indexOf("NO APLICA")).toString(),false)
            else->
                autoCompletePhysicalDistribution.setText(autoCompletePhysicalDistribution.adapter.getItem(0).toString(),false)
        }
        
        // Configurar click listener para abrir dropdown
        autoCompletePhysicalDistribution.setOnClickListener {
            autoCompletePhysicalDistribution.showDropDown()
        }
        
        autoCompletePhysicalDistribution.isEnabled = true

    }
    private fun loadOperation(o: Operation) {
//        o.operationID=31
        val apiInterface = UserApiService.create(requireContext()).getSaleByID(o)
        apiInterface.enqueue(object : Callback<Operation> {
            override fun onResponse(call: Call<Operation>, response: Response<Operation>) {

                if (response.body() != null) {
                    operation = response.body()!!
                    textViewClientNames.text = operation.clientFullName
                    loadProductStoreInWarehouse(warehouse)
                    // fabSummary.callOnClick()
                }
            }

            override fun onFailure(call: Call<Operation>, t: Throwable) {
                Log.d("MIKE", "loadOperation. Algo salio mal..." + t.message.toString())
                hasLoadedProducts = true
                if (::loadingProductsLayout.isInitialized) {
                    loadingProductsLayout.visibility = View.GONE
                }
                Toast.makeText(globalContext, "Error al cargar la operación. Intente nuevamente.", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun updateTotal() {
        var counter = 0
        var total = 0.0
        var totalFree = 0.0
        list.forEach {
            counter += it.quantity
            if(it.productActiveType == "01"){  // PRODUCTO
                total += it.quantity * it.priceSale
            }else if(it.productActiveType == "02"){  // REGALO
                totalFree += it.quantity * it.priceSale
            }
        }
//        val totalF1:Double = String.format("%.2f", total).toDouble()
        val totalF3:Double = Math.round(total * 1000.0) / 1000.0
        val totalF1:Double = Math.round(totalF3 * 100.0) / 100.0
        val totalFreeF3:Double = Math.round(totalFree * 1000.0) / 1000.0
        val totalFreeF1:Double = Math.round(totalFreeF3 * 100.0) / 100.0
        textViewTotal.text = totalF1.toString()
        if(this::textViewTotalFree.isInitialized){
            textViewTotalFree.text = totalFreeF1.toString()
        }
        textViewItems.text = counter.toString()
        if(this::textViewDialogTotal.isInitialized){
            textViewDialogTotal.text = totalF1.toString()
            textViewDialogTotalFree.text = totalFreeF1.toString()
            textViewDialogItems.text = counter.toString()

            val subtotal:Double = textViewDialogSubtotal.text.toString().replace("S/", "").trim().toDouble()
            val balance: Double = totalF1 - subtotal
            editTextMethodPrice.setText(balance.toString())


        }
    }

    private fun loadProductStoreInWarehouse(w: Warehouse) {
        w.userID = operation.userID
        val apiInterface = UserApiService.create(requireContext()).getStockInWarehouse(w)
            .subscribeOn(Schedulers.io())
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe({ responseData ->
                Log.d("Mike", "loadProductStoreInWarehouse ${responseData?.size.toString()}")
                if(responseData != null && responseData.isNotEmpty()){
                    list = responseData
                    list.forEach { product -> product.priceStandard = product.priceSale }
                    operation.details.forEach { operationDetail ->
                        if(operationDetail.quantity>0){
                            val element = list.find { it.productID == operationDetail.productID }
                            val getPosition = list.indexOfFirst { it.productID == operationDetail.productID }
                            element?.quantity = operationDetail.quantity
                            element?.positionInAdapter = getPosition
                            if (element != null && operationDetail.price > 0) {
                                element.priceSale = operationDetail.price
                                element.isWholesaleSelected = kotlin.math.abs(operationDetail.price - element.priceWholesale) <
                                        kotlin.math.abs(operationDetail.price - element.priceStandard)
                            }
                            list[getPosition] = element!!
                        }
                    }
                    updateTotal()
                    fabSummary.callOnClick()
                    setupBrandFilter()
                    applyFilters()
                }
                hasLoadedProducts = true
                if (::loadingProductsLayout.isInitialized) {
                    loadingProductsLayout.visibility = View.GONE
                }
            }, { error ->
                Log.d("Mike", error.toString())
                hasLoadedProducts = true
                if (::loadingProductsLayout.isInitialized) {
                    loadingProductsLayout.visibility = View.GONE
                }
                Toast.makeText(globalContext, "Error al cargar productos. Intente nuevamente.", Toast.LENGTH_SHORT).show()
            })

    }

    private fun setupBrandFilter() {
        val brandCounts = list.map { it.productBrandName }.filter { it.isNotBlank() }
            .groupingBy { it }.eachCount().toSortedMap()
        val labels = mutableListOf("$ALL_BRANDS_FILTER (${list.size})")
        brandCounts.forEach { (brand, count) -> labels.add("$brand ($count)") }
        val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, labels)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerBrandFilter.adapter = adapter
    }

    // Quita el " (N)" que se agrega a cada opción del spinner para mostrar el conteo por marca
    private fun brandNameFromLabel(label: String) = label.replace(Regex("\\s*\\(\\d+\\)$"), "")

    private var lastFilterKey: Pair<String, String>? = null

    private fun applyFilters() {
        val query = searchViewProduct.query?.toString() ?: ""
        val selectedLabel = spinnerBrandFilter.selectedItem as? String ?: ALL_BRANDS_FILTER
        val filterKey = query to selectedLabel
        // El spinner dispara su propio onItemSelected justo después de reconstruir su adapter
        // en cada carga (setupBrandFilter), lo que duplicaría este filtrado/re-bind si no se evita.
        if (filterKey == lastFilterKey) return
        lastFilterKey = filterKey

        val selectedBrand = brandNameFromLabel(selectedLabel)
        val filterList = list.filter { product ->
            val matchesQuery = query.isBlank() ||
                    product.productSaleName.lowercase().contains(query.lowercase()) ||
                    product.productCode.toString().contains(query)
            val matchesBrand = selectedBrand == ALL_BRANDS_FILTER || product.productBrandName == selectedBrand
            matchesQuery && matchesBrand
        } as ArrayList<Product>

        // Evita el falso "sin resultados" mientras la carga inicial todavía está en curso.
        if (filterList.isEmpty() && hasLoadedProducts) {
            Toast.makeText(globalContext, "No se encontraron productos", Toast.LENGTH_LONG).show()
        }
        productStoreAdapter.getFilter(filterList)
    }

    private fun openModal(p: Product){
        val inflater = LayoutInflater.from(globalContext)
        val v = inflater.inflate(R.layout.dialog_show_image, null)
        val btnClose = v.findViewById<Button>(R.id.btnClose)
        val imageViewProduct = v.findViewById<ImageView>(R.id.imageViewProduct)
        Picasso.get().load(p.productPath).into(imageViewProduct)
        val addDialog = AlertDialog.Builder(globalContext)
        addDialog.setView(v)
        addDialog.setTitle(p.productSaleName)
        val dialog: AlertDialog = addDialog.create()
        dialog.show()
        btnClose.setOnClickListener{
            dialog.dismiss()
        }
    }
    private fun showLoading() {
        loadingLayout.visibility = View.VISIBLE
        dialogClose.isEnabled = false
//        dialogUpdate.isEnabled = false
        dialogTerminate.isEnabled = false
    }

    private fun hideLoading() {
        loadingLayout.visibility = View.GONE
        dialogClose.isEnabled = true
//        dialogUpdate.isEnabled = true
        dialogTerminate.isEnabled = true
    }

    private fun addInfo(){
        val inflater = LayoutInflater.from(globalContext)
        val v = inflater.inflate(R.layout.dialog_confirm_dispatch, null)
        val buttonAddPayment = v.findViewById<Button>(R.id.buttonAddPayment)
        layoutPaymentList = v.findViewById(R.id.layoutPaymentList)
        layoutListItem = v.findViewById(R.id.layoutList)
        textViewDialogTotal = v.findViewById(R.id.textViewDialogTotal)
        textViewDialogSubtotal = v.findViewById(R.id.textViewDialogSubtotal)
        textViewDialogItems = v.findViewById(R.id.textViewDialogItems)
        textViewDialogTotalFree = v.findViewById(R.id.textViewDialogTotalFree)
        autoCompletePhysicalDistribution = v.findViewById(R.id.autoCompletePhysicalDistribution)

        autoCompleteDocumentType = v.findViewById(R.id.autoCompleteDocumentType)
        loadDocumentType()
        loadPhysicalDistribution()
        editTextMethodPrice = v.findViewById(R.id.editTextMethodPrice)
        val autoCompleteMethodName = v.findViewById<AutoCompleteTextView>(R.id.autoCompleteMethodName)
        val listMethod = listOf("CONTADO", "YAPE", "BCP - DEPOSITO", "CREDITO", "VENTAS SUNAT")
        val adapter = ArrayAdapter(
            globalContext!!,
            android.R.layout.simple_spinner_dropdown_item,
            listMethod
        )
        autoCompleteMethodName.keyListener = null
        autoCompleteMethodName.setAdapter(adapter)
        autoCompleteMethodName.setText(
            autoCompleteMethodName.adapter.getItem(0).toString(),
            false
        )
        
        // Configurar click listener para abrir dropdown
        autoCompleteMethodName.setOnClickListener {
            autoCompleteMethodName.showDropDown()
        }
        
        autoCompleteMethodName.setOnItemClickListener { adapterView, view, i, l ->
            val balance: Double = textViewDialogTotal.text.toString().toDouble() - textViewDialogSubtotal.text.toString().toDouble()
            editTextMethodPrice.setText(balance.toString())
        }
        if (paymentMethodList.isEmpty()){
            val total: String = textViewTotal.text.toString()
            editTextMethodPrice.setText(total)
        }
        paymentMethodList.forEach { (key, value) ->

            val inflaterPaymentMethod = LayoutInflater.from(globalContext)
            val viewPaymentMethod = inflaterPaymentMethod.inflate(R.layout.item_payment_method, null)
            val textViewPaymentMethodName = viewPaymentMethod.findViewById<TextView>(R.id.textViewPaymentMethodName)
            val textViewPaymentMethodPrice = viewPaymentMethod.findViewById<TextView>(R.id.textViewPaymentMethodPrice)
            val btnRemove = viewPaymentMethod.findViewById<Button>(R.id.buttonRemovePaymentMethodItem)

            var way: String = "CONTADO"
            when(key){
                "cash" -> way = "CONTADO"
                "yape" -> way = "YAPE"
                "bcp" -> way = "BCP - DEPOSITO"
                "credit" -> way = "CREDITO"
                "sunat_sales" -> way = "VENTAS SUNAT"
            }
            Log.d("MIKE", "way... $way value... $value")
            textViewPaymentMethodName.text = way
            textViewPaymentMethodPrice.text = "S/ $value"

            btnRemove.setOnClickListener {
                removePaymentMethodItem(viewPaymentMethod)
                paymentMethodList.remove(key)
                updatePaymentMethodTotal()
            }

            layoutPaymentList.addView(viewPaymentMethod)
        }

        list.forEach { item ->

            if (item.quantity>0){
                val inflaterOperationDetail = LayoutInflater.from(globalContext)
                val viewOperationDetail = inflaterOperationDetail.inflate(R.layout.item_operation_detail_view, null)

                val btnRemove = viewOperationDetail.findViewById<Button>(R.id.buttonRemoveItem)
                val btnPlus = viewOperationDetail.findViewById<Button>(R.id.buttonPlus)
                val btnMinus = viewOperationDetail.findViewById<Button>(R.id.buttonMinus)
                val textViewProductName = viewOperationDetail.findViewById<TextView>(R.id.textViewProductName)
                val textViewQuantity = viewOperationDetail.findViewById<TextView>(R.id.textViewQuantity)
                val textViewSku = viewOperationDetail.findViewById<TextView>(R.id.textViewSku)
                val editTextPrice = viewOperationDetail.findViewById<EditText>(R.id.editTextPrice)
                textViewProductName.text = item.productSaleName
                textViewSku.text = item.productSku
                textViewQuantity.text = item.quantity.toString()
                editTextPrice?.setText(item.priceSale.toString())
                layoutListItem.addView(viewOperationDetail)


                editTextPrice.setOnKeyListener(View.OnKeyListener {v, keycode, event ->
                    if (event.action == KeyEvent.ACTION_UP){
                        Log.d("MIKE", keycode.toString())
                        Log.d("MIKE", editTextPrice.text.toString())
                        val textPrice = editTextPrice.text.toString()
                        if (textPrice.isNotEmpty() && textPrice.toDouble() > 0){
                            item.priceSale = textPrice.toDouble()
                            updateTotal()
                        }

                    }
                    false
                })

                btnRemove.setOnClickListener {
                    layoutListItem.removeView(viewOperationDetail)
                    item.quantity = 0
                    updateTotal()
//                    recyclerViewProductStore.adapter?.notifyDataSetChanged()
                    recyclerViewProductStore.adapter?.notifyItemChanged(item.positionInAdapter)

                }

                btnPlus.setOnClickListener {
                    if (item.quantity < item.stock) {
                        item.quantity += 1
                        textViewQuantity.text = item.quantity.toString()
                        updateTotal()
//                        recyclerViewProductStore.adapter?.notifyDataSetChanged()
                        recyclerViewProductStore.adapter?.notifyItemChanged(item.positionInAdapter)

                    }
                }

                btnMinus.setOnClickListener {
                    if (item.quantity >= 1) {
                        item.quantity -= 1
                        textViewQuantity.text = item.quantity.toString()
                        updateTotal()
//                        recyclerViewProductStore.adapter?.notifyDataSetChanged()
                        recyclerViewProductStore.adapter?.notifyItemChanged(item.positionInAdapter)

                    }

                }
            }

        }

        buttonAddPayment.setOnClickListener {
            if (editTextMethodPrice.text.toString().isNotEmpty()){
                var selectedItem = "cash"
                val value = autoCompleteMethodName.text.toString()
                val amount = editTextMethodPrice.text.toString().toDouble()

                when (value) {
                    "CONTADO" -> {selectedItem = "cash"}
                    "YAPE" -> {selectedItem = "yape"}
                    "BCP - DEPOSITO" -> {selectedItem = "bcp"}
                    "CREDITO" -> {selectedItem = "credit"}
                    "VENTAS SUNAT" -> {selectedItem = "sunat_sales"}
                }

                val searchPaymentMethod = paymentMethodList.filter { (key, _) -> key == selectedItem }
                if (searchPaymentMethod.isEmpty()) {
                    val inflaterMethod = LayoutInflater.from(globalContext)
                    val viewMethod = inflaterMethod.inflate(R.layout.item_payment_method, null)

                    val textViewPaymentMethodName = viewMethod.findViewById<TextView>(R.id.textViewPaymentMethodName)
                    val textViewPaymentMethodPrice = viewMethod.findViewById<TextView>(R.id.textViewPaymentMethodPrice)
                    val btnRemove = viewMethod.findViewById<Button>(R.id.buttonRemovePaymentMethodItem)

                    textViewPaymentMethodName.text = value
                    textViewPaymentMethodPrice.text = "S/ $amount"

                    paymentMethodList[selectedItem] = amount
                    updatePaymentMethodTotal()

                    btnRemove.setOnClickListener {
                        removePaymentMethodItem(viewMethod)
                        paymentMethodList.remove(selectedItem)
                        updatePaymentMethodTotal()
                    }

                    editTextMethodPrice.setText("")
                    val inputManager = globalContext?.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                    editTextMethodPrice.closeKeyBoard(inputManager)
                    editTextMethodPrice.clearFocus()

                    layoutPaymentList.addView(viewMethod)
                }else {
                    autoCompleteMethodName.showDropDown()
                    Toast.makeText(globalContext, "Ya existe el metodo de pago", Toast.LENGTH_LONG)
                        .show()
                }
            }else {
                Toast.makeText(globalContext, "Verifique el monto", Toast.LENGTH_LONG).show()
            }
        }

        loadingLayout = v.findViewById(R.id.loadingLayout)
        dialogClose = v.findViewById(R.id.dialog_close)
//        dialogUpdate = v.findViewById(R.id.dialog_update)
        dialogTerminate = v.findViewById(R.id.dialog_terminate)

        val addDialog = AlertDialog.Builder(globalContext)
        addDialog.setView(v)
        addDialog.setTitle("RESUMEN DE VENTA")
        addDialog.setCancelable(false)

        currentDialog = addDialog.create()
        currentDialog.show()

        dialogClose.setOnClickListener{
            if (!isProcessing) {
                currentDialog.dismiss()
            }
        }
        
        dialogTerminate.setOnClickListener{
            if (isProcessing) return@setOnClickListener

            val payed = textViewSubtotal.text.toString().toDouble()
            val totalSale = textViewTotal.text.toString().toDouble()
            if (totalSale >= 0 && totalSale == payed) {
                isProcessing = true
                showLoading()
                terminateRestQuotation()
            } else {
                Toast.makeText(globalContext, "Verificar Venta.", Toast.LENGTH_SHORT).show()
//                dialogUpdate.visibility = View.VISIBLE
                dialogTerminate.visibility = View.VISIBLE
            }
        }

//        dialogUpdate.setOnClickListener{
//            val totalSale = textViewTotal.text.toString().toDouble()
//            if (totalSale > 0) {
//                updateRestQuotation()
//                Toast.makeText(globalContext, "Cotizacion actualizada.", Toast.LENGTH_SHORT).show()
//            }else {
//                Toast.makeText(globalContext, "Verificar cotizacion.", Toast.LENGTH_SHORT).show()
//            }
//            currentDialog.dismiss()
//        }
    }

    private fun terminateRestQuotation(){
        // 1. Validación de tipo de documento
        if (autoCompleteDocumentType.text.isNullOrEmpty()) {
            hideLoading()
            isProcessing = false
            Toast.makeText(globalContext, "Seleccione un tipo de documento", Toast.LENGTH_LONG).show()
            return
        }

        // Validación de factura con RUC
        if (autoCompleteDocumentType.text.toString() == "FACTURA" && operation.clientDocumentType != "RUC") {
            hideLoading()
            isProcessing = false
            Toast.makeText(globalContext, "Solo se puede emitir factura a clientes con RUC", Toast.LENGTH_LONG).show()
            return
        }

        // 2. Validación de distribución física
        if (autoCompletePhysicalDistribution.text.isNullOrEmpty()) {
            hideLoading()
            isProcessing = false
            Toast.makeText(globalContext, "Seleccione un tipo de distribución física", Toast.LENGTH_LONG).show()
            return
        }

        // 3. Validación de métodos de pago
        if (paymentMethodList.isEmpty()) {
            hideLoading()
            isProcessing = false
            Toast.makeText(globalContext, "Debe agregar al menos un método de pago", Toast.LENGTH_LONG).show()
            return
        }

        // 4. Validación del total y monto pagado
        val totalVenta = textViewTotal.text.toString().toDoubleOrNull() ?: 0.0
        val totalPagado = textViewSubtotal.text.toString().toDoubleOrNull() ?: 0.0
        if (totalVenta < 0) {
            hideLoading()
            isProcessing = false
            Toast.makeText(globalContext, "El total de la venta debe ser mayor a 0", Toast.LENGTH_LONG).show()
            return
        }
        if (totalVenta != totalPagado) {
            hideLoading()
            isProcessing = false
            Toast.makeText(globalContext, "El monto pagado debe ser igual al total de la venta", Toast.LENGTH_LONG).show()
            return
        }

        // Procesar distribución física
        when(autoCompletePhysicalDistribution.text.toString()){
            "TIRAS"->operation.physicalDistribution="01"
            "SUELTAS"->operation.physicalDistribution="02"
            "NO APLICA"->operation.physicalDistribution="NA"
        }

        // Procesar tipo de documento
        when(autoCompleteDocumentType.text.toString()){
            "TICKET"->operation.documentType="01"
            "BOLETA"->operation.documentType="02"
            "FACTURA"->operation.documentType="03"
        }

        operation.paymentMethods = paymentMethodList
        operation.details.clear()

        // 5. Validación de productos
        var hayProductos = false
        list.forEach {
            if(it.quantity > 0){
                if (it.priceSale < 0) {
                    hideLoading()
                    isProcessing = false
                    Toast.makeText(globalContext, "Hay productos con precio inválido", Toast.LENGTH_LONG).show()
                    return
                }
                val detail: Operation.OperationDetail = Operation.OperationDetail()
                detail.productTariffID = it.productTariffID
                detail.price = it.priceSale
                detail.quantity = it.quantity
                operation.details.add(detail)
                hayProductos = true
            }
        }

        if (!hayProductos) {
            hideLoading()
            isProcessing = false
            Toast.makeText(globalContext, "Debe agregar al menos un producto", Toast.LENGTH_LONG).show()
            return
        }

        // 6. Validación de usuario
        if (operation.userID <= 0) {
            hideLoading()
            isProcessing = false
            Toast.makeText(globalContext, "Verificar user", Toast.LENGTH_LONG).show()
            return
        }

        sendApiTerminateQuotation()
    }

    private fun sendApiTerminateQuotation(){
        val apiInterface = UserApiService.create(requireContext()).sendTerminateQuotationData(operation)
        apiInterface.enqueue(object : Callback<Operation>{
            override fun onResponse(call: Call<Operation>, response: Response<Operation>) {
                if (response.isSuccessful && response.body() != null) {
                    // ✅ Respuesta exitosa
                    operation = response.body()!!
                    val bundle = arguments
                    bundle!!.putString("operationID", operation.operationID.toString())

                    val documentType = autoCompleteDocumentType.text.toString()
                    currentDialog.dismiss()

                    if (documentType == "TICKET") {
                        findNavController().navigate(R.id.action_dispatchFragment_to_printActivity, bundle)
                    } else {
                        if (operation.pseSent) {
                            findNavController().navigate(R.id.action_dispatchFragment_to_printActivity, bundle)
                        } else {
                            Toast.makeText(globalContext, operation.messageStatus, Toast.LENGTH_LONG).show()
                            findNavController().navigate(R.id.action_dispatchFragment_to_saleRealizedFragment, bundle)
                        }
                    }
                } else {
                    // ❌ Manejar errores HTTP (403, 401, etc.)
                    hideLoading()
                    isProcessing = false

                    var errorMessage = "Error al procesar el pedido"

                    try {
                        val errorBody = response.errorBody()?.string()
                        Log.d("MIKE", "Error body: $errorBody")

                        if (!errorBody.isNullOrEmpty()) {
                            // Si backend devuelve JSON con {"detail": "..."}
                            if (errorBody.trim().startsWith("{")) {
                                val gson = Gson()
                                val errorResponse = gson.fromJson(errorBody, Map::class.java)
                                errorMessage = errorResponse["detail"] as? String ?: errorMessage
                            } else {
                                // Si backend devuelve texto plano (string)
                                errorMessage = errorBody
                            }
                        }
                    } catch (e: Exception) {
                        Log.d("MIKE", "Error parsing error response: ${e.message}")
                    }
                    Toast.makeText(globalContext, errorMessage, Toast.LENGTH_LONG).show()
                }
            }

            override fun onFailure(call: Call<Operation>, t: Throwable) {
                hideLoading()
                isProcessing = false
                Toast.makeText(globalContext, "Error de conexión: ${t.message}", Toast.LENGTH_LONG).show()
            }
        })
    }
    private fun updateRestQuotation(){

        when(autoCompletePhysicalDistribution.text.toString()){
            "TIRAS"->operation.physicalDistribution="01"
            "SUELTAS"->operation.physicalDistribution="02"
            "NO APLICA"->operation.physicalDistribution="NA"
        }
        operation.details.clear()

        list.forEach {
            if(it.quantity>0){
                val detail: Operation.OperationDetail = Operation.OperationDetail()
                detail.productTariffID = it.productTariffID
                detail.price = it.priceSale
                detail.quantity = it.quantity
//                detail.batchCode = it.batchCode
//                detail.batchStock = it.batchStock

                operation.details.add(detail)
            }
        }
        if (operation.userID>0)
            sendApiUpdateQuotation()
        else
            Toast.makeText(globalContext, "Verificar user", Toast.LENGTH_LONG).show()

    }

    private fun sendApiUpdateQuotation(){

        val apiInterface = UserApiService.create(requireContext()).sendUpdateQuotationData(operation)
        apiInterface.enqueue(object : Callback<Operation>{
            override fun onResponse(call: Call<Operation>, response: Response<Operation>) {
                val bundle = arguments
                bundle!!.putInt("userID", operation.userID)
                bundle.putInt("vehicleID", operation.warehouseID)
                findNavController().navigate(R.id.action_dispatchFragment_to_saleRealizedFragment, bundle)
            }

            override fun onFailure(call: Call<Operation>, t: Throwable) {
                Log.d("MIKE", "sendApiUpdateQuotation onFailure: " + t.message.toString())
            }

        })

    }


    private fun loadDocumentType(){
        val listMethod = listOf("TICKET", "BOLETA", "FACTURA")
        val adapter = ArrayAdapter(
            globalContext!!,
            android.R.layout.simple_spinner_dropdown_item,
            listMethod
        )
        autoCompleteDocumentType.keyListener = null
        autoCompleteDocumentType.setAdapter(adapter)

        when(operation.clientDocumentType){
            "DNI"->
                autoCompleteDocumentType.setText(autoCompleteDocumentType.adapter.getItem(listMethod.indexOf("BOLETA")).toString(),false)
            "RUC"->
                autoCompleteDocumentType.setText(autoCompleteDocumentType.adapter.getItem(listMethod.indexOf("FACTURA")).toString(),false)
            else->
                autoCompleteDocumentType.setText(autoCompleteDocumentType.adapter.getItem(0).toString(),false)
        }
        
        // Configurar click listener para abrir dropdown
        autoCompleteDocumentType.setOnClickListener {
            autoCompleteDocumentType.showDropDown()
        }

    }

    private fun removePaymentMethodItem(view: View) {
        layoutPaymentList.removeView(view)
    }

    private fun updatePaymentMethodTotal() {
        var total = 0.0
        paymentMethodList.forEach { (_, value) ->
            total += value
        }
//        val totalF1:Double = String.format("%.2f", total).toDouble()
        val totalF3:Double = Math.round(total * 1000.0) / 1000.0
        val totalF1:Double = Math.round(totalF3 * 100.0) / 100.0
        textViewSubtotal.text = totalF1.toString()
        if(this::textViewDialogSubtotal.isInitialized){
            textViewDialogSubtotal.text = totalF1.toString()
            val balance: Double = textViewTotal.text.toString().toDouble() - totalF1
            editTextMethodPrice.setText(balance.toString())
        }
    }

    private fun View.closeKeyBoard(inputMethodManager: InputMethodManager) {
        inputMethodManager.hideSoftInputFromWindow(windowToken, 0)
    }
}