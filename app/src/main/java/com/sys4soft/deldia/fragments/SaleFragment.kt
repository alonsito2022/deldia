package com.sys4soft.deldia.fragments

import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.sys4soft.deldia.R
import com.sys4soft.deldia.adapter.ProductSaleAdapter
import com.sys4soft.deldia.localdatabase.Preference
import com.sys4soft.deldia.models.Operation
import com.sys4soft.deldia.models.Person
import com.sys4soft.deldia.models.Product
import com.sys4soft.deldia.models.Warehouse
import com.sys4soft.deldia.retrofit.UserApiService
import com.sys4soft.deldia.utils.addKeyboardVisibilityListener
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.squareup.picasso.Picasso
import com.google.gson.Gson
import io.reactivex.android.schedulers.AndroidSchedulers
import io.reactivex.schedulers.Schedulers
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.text.SimpleDateFormat
import java.util.*


class SaleFragment : Fragment() {

    companion object {
        private const val ALL_BRANDS_FILTER = "Todas las marcas"
    }

    //    private lateinit var textInputEditTextClientNames: TextInputEditText
    private lateinit var textViewClientNames: TextView
    private lateinit var textViewClientAddress: TextView
    private lateinit var autoCompleteDocumentType: AutoCompleteTextView
    private lateinit var autoCompletePhysicalDistribution: AutoCompleteTextView
    private lateinit var searchViewProduct: SearchView
    private lateinit var spinnerBrandFilter: Spinner
    private lateinit var recyclerViewProductStore: RecyclerView
    private lateinit var productSaleAdapter: ProductSaleAdapter
    private lateinit var fabSummary: MaterialButton

    private lateinit var textViewTotal: TextView
    private lateinit var textViewItems: TextView
    private lateinit var textViewSubtotal: TextView
    private lateinit var textViewTotalFree: TextView

    private lateinit var textViewDialogTotal: TextView
    private lateinit var textViewDialogItems: TextView
    private lateinit var textViewDialogSubtotal: TextView
    private lateinit var textViewDialogTotalFree: TextView

    private lateinit var switchShowImages: Switch
    private lateinit var refreshLayout: SwipeRefreshLayout
    private lateinit var buttonRefresh: Button

    private var globalContext: Context? = null

    private var warehouse: Warehouse = Warehouse()
    private var person: Person = Person()
    private var operation: Operation = Operation()
    private var list = arrayListOf<Product>()
    private lateinit var preference: Preference


    private var paymentMethodList: MutableMap<String, Double> = mutableMapOf()

    private lateinit var layoutPaymentList: LinearLayout
    private lateinit var layoutListItem: LinearLayout
    private lateinit var loadingLayout: FrameLayout
    private lateinit var loadingProductsLayout: FrameLayout
    private var hasLoadedProducts = false
    private lateinit var currentDialog: AlertDialog
    private lateinit var dialogClose: Button
    private lateinit var dialogSave: Button
    private var isProcessing = false

    private lateinit var bottomBar: View
    private var rootView: View? = null
    private var keyboardVisibilityListener: ViewTreeObserver.OnGlobalLayoutListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        globalContext = this.activity
        preference = Preference(globalContext)
        val bundle = arguments
        
        // Restaurar estado guardado si existe
        savedInstanceState?.let { savedState ->
            restoreSaleState(savedState)
        } ?: run {
            // Inicializar datos básicos desde bundle si no hay estado guardado
            operation.userID = bundle!!.getInt("userID")
            warehouse.warehouseID = bundle.getInt("vehicleID")
            warehouse.warehouseName = bundle.getString("vehicleLicensePlate").toString()
            person.personID = bundle.getInt("personID")
            person.fullName = bundle.getString("personFullName").toString()
            person.address = bundle.getString("personAddress").toString()
            person.documentNumber = bundle.getString("personDocumentNumber").toString()
            person.documentType = bundle.getString("personDocumentType").toString()
            person.physicalDistribution = bundle.getString("physicalDistribution").toString()
            person.physicalDistributionDisplay = bundle.getString("physicalDistributionDisplay").toString()
            operation.routeDate = bundle.getString("routeDate").toString()
        }

        warehouse.userID = operation.userID

        val formatter = SimpleDateFormat("yyyy-MM-dd")
        val date = formatter.parse(operation.routeDate)
        val calendar = Calendar.getInstance()
        calendar.time = date
        person.visitDay = calendar.get(Calendar.DAY_OF_WEEK)
        when(person.visitDay){
            1-> person.visitDayDisplay = "DOMINGO"
            2-> person.visitDayDisplay = "LUNES"
            3-> person.visitDayDisplay = "MARTES"
            4-> person.visitDayDisplay = "MIERCOLES"
            5-> person.visitDayDisplay = "JUEVES"
            6-> person.visitDayDisplay = "VIERNES"
            7-> person.visitDayDisplay = "SABADO"
        }
        if(person.documentType=="01") person.documentTypeDisplay="DNI"
        else if(person.documentType=="06") person.documentTypeDisplay="RUC"

        loadProductStoreInWarehouse()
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

        when(person.documentType){
            "01"->
                autoCompleteDocumentType.setText(autoCompleteDocumentType.adapter.getItem(listMethod.indexOf("BOLETA")).toString(),false)
            "06"->
                autoCompleteDocumentType.setText(autoCompleteDocumentType.adapter.getItem(listMethod.indexOf("FACTURA")).toString(),false)
            else->
                autoCompleteDocumentType.setText(autoCompleteDocumentType.adapter.getItem(0).toString(),false)
        }
        
        // Configurar click listener para abrir dropdown
        autoCompleteDocumentType.setOnClickListener {
            autoCompleteDocumentType.showDropDown()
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
        autoCompletePhysicalDistribution.setText(
            adapter.getItem(listPhysicalDistribution.indexOf(person.physicalDistributionDisplay)).toString(),
            false
        )
        
        // Configurar click listener para abrir dropdown
        autoCompletePhysicalDistribution.setOnClickListener {
            autoCompletePhysicalDistribution.showDropDown()
        }
        
        autoCompletePhysicalDistribution.isEnabled = true

    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        saveSaleState(outState)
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

    private fun saveSaleState(outState: Bundle) {
        try {
            // Guardar datos básicos
            outState.putInt("userID", operation.userID)
            outState.putInt("vehicleID", warehouse.warehouseID)
            outState.putString("vehicleLicensePlate", warehouse.warehouseName)
            outState.putInt("personID", person.personID)
            outState.putString("personFullName", person.fullName)
            outState.putString("personAddress", person.address)
            outState.putString("personDocumentNumber", person.documentNumber)
            outState.putString("personDocumentType", person.documentType)
            outState.putString("physicalDistribution", person.physicalDistribution)
            outState.putString("physicalDistributionDisplay", person.physicalDistributionDisplay)
            outState.putString("routeDate", operation.routeDate)
            
            // Guardar lista de productos
            val gson = Gson()
            val productsJson = gson.toJson(list)
            outState.putString("saleProducts", productsJson)
            
            Log.d("SaleFragment", "Estado de venta guardado: ${list.size} productos")
        } catch (e: Exception) {
            Log.e("SaleFragment", "Error al guardar estado: ${e.message}")
        }
    }

    private fun restoreSaleState(savedState: Bundle) {
        try {
            // Restaurar datos básicos
            operation.userID = savedState.getInt("userID")
            warehouse.warehouseID = savedState.getInt("vehicleID")
            warehouse.warehouseName = savedState.getString("vehicleLicensePlate", "")
            person.personID = savedState.getInt("personID")
            person.fullName = savedState.getString("personFullName", "")
            person.address = savedState.getString("personAddress", "")
            person.documentNumber = savedState.getString("personDocumentNumber", "")
            person.documentType = savedState.getString("personDocumentType", "")
            person.physicalDistribution = savedState.getString("physicalDistribution", "")
            person.physicalDistributionDisplay = savedState.getString("physicalDistributionDisplay", "")
            operation.routeDate = savedState.getString("routeDate", "")
            
            // Restaurar lista de productos
            val productsJson = savedState.getString("saleProducts", "")
            if (productsJson.isNotEmpty()) {
                val gson = Gson()
                val restoredProducts = gson.fromJson(productsJson, Array<Product>::class.java).toList()
                list.clear()
                list.addAll(restoredProducts)
                
                Log.d("SaleFragment", "Estado de venta restaurado: ${list.size} productos")
            }
        } catch (e: Exception) {
            Log.e("SaleFragment", "Error al restaurar estado: ${e.message}")
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // Inflate the layout for this fragment
        return inflater.inflate(R.layout.fragment_sale, container, false)
    }

    private fun setupRecyclerView() {
        // Configurar el LayoutManager con optimizaciones
        val layoutManager = LinearLayoutManager(requireContext())
        recyclerViewProductStore.apply {
            this.layoutManager = layoutManager
            setHasFixedSize(true)
            setItemViewCacheSize(20)
            isNestedScrollingEnabled = true  // Habilitar scroll
            recycledViewPool.setMaxRecycledViews(0, 15)
        }

        val userRoleName = preference.getData("userRoleName")
        val canSelectWholesalePrice = userRoleName.equals("PREVENTISTA_MAYORISTA", ignoreCase = true) ||
                userRoleName.equals("REPARTIDOR", ignoreCase = true)
        productSaleAdapter = ProductSaleAdapter(list, canSelectWholesalePrice).apply {
            setHasStableIds(true)
            setOnQuantityChangeListener(object : ProductSaleAdapter.OnQuantityChangeListener{
                override fun onQuantityChanged(id: Int, quantity: String) {
                    val pos = list.indexOfFirst { it.productID == id }

                    if (pos != -1) {
                        var newSubtotal = 0.0
                        var newQuantity = 0
                        val product = list[pos]
                        if(quantity.isNotBlank()){
                            if(quantity.toInt() <= product.stock){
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
        }
        recyclerViewProductStore.adapter = productSaleAdapter


    }
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

//        val paymentRef = pickingReference.child("gangs").child(preference.getData("gangID")).child("users").child(preference.getData("userID"))
//        paymentRef.setValue(null)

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

        textViewClientNames = view.findViewById(R.id.textViewClientNames)
        textViewClientAddress = view.findViewById(R.id.textViewClientAddress)
        textViewClientNames.text = person.fullName
        textViewClientAddress.text = person.address
        recyclerViewProductStore = view.findViewById(R.id.recyclerViewProductStore)
        switchShowImages = view.findViewById(R.id.switchShowImages)
        switchShowImages.setOnCheckedChangeListener { _, isChecked ->
            list.forEach { item ->item.showImage=isChecked}
            recyclerViewProductStore.adapter?.notifyDataSetChanged()
        }

        setupRecyclerView()

        loadingProductsLayout = view.findViewById(R.id.loadingProductsLayout)
        // Si la lista ya viene poblada (restaurada), no hay nada que esperar.
        if (list.isNotEmpty()) hasLoadedProducts = true
        loadingProductsLayout.visibility = if (hasLoadedProducts) View.GONE else View.VISIBLE

        textViewTotal = view.findViewById(R.id.textViewTotal)
        textViewTotalFree = view.findViewById(R.id.textViewTotalFree)
        buttonRefresh = view.findViewById(R.id.buttonRefresh)
        buttonRefresh.setOnClickListener {
            loadProductStoreInWarehouse()
        }
        textViewItems = view.findViewById(R.id.textViewItems)
        textViewSubtotal = view.findViewById(R.id.textViewSubtotal)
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
        // Cubre el caso en que la lista ya venga poblada (restaurada) al crear la vista;
        // si se está cargando desde red, loadProductStoreInWarehouse() la vuelve a poblar al llegar la respuesta.
        setupBrandFilter()

        fabSummary = view.findViewById(R.id.fabSummary)
        fabSummary.setOnClickListener {

//            if (checkQuantities()){
                updateTotal()
                addInfo()
                updateTotal()
                updatePaymentMethodTotal()
//            }
//            else{
//                Toast.makeText(globalContext, "Verificar cantidades. Productos chicos (x12); medianos (x6) grandes (x1)", Toast.LENGTH_LONG).show()
//
//            }

        }
    }

    private fun checkQuantities(): Boolean {
        var isValid = true
        list.forEach {
            if(it.priceSale > 3.3){
                // big
            }
            else if(it.priceSale > 2 && it.priceSale <= 3.3){
                // medium
                if (it.quantity % 6 != 0) isValid = false
            }
            else if(it.priceSale > 0.8 && it.priceSale <= 2){
                // small
                if (it.quantity % 6 != 0) isValid = false
            }
        }
        return isValid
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
        }
    }

    private fun loadProductStoreInWarehouse() {
        if (::loadingProductsLayout.isInitialized) {
            loadingProductsLayout.visibility = View.VISIBLE
        }
        val apiInterface = UserApiService.create(requireContext()).getStockInWarehouse(warehouse)
            .subscribeOn(Schedulers.io())
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe({ responseData ->
                responseData?.let {
                    it.forEach { product -> product.priceStandard = product.priceSale }
                    list.clear()
                    list.addAll(it)
                    hasLoadedProducts = true
                    setupBrandFilter()
                    applyFilters()
                }
                if (::loadingProductsLayout.isInitialized) {
                    loadingProductsLayout.visibility = View.GONE
                }
            }, { error ->
                Log.e("SaleFragment", "Error loading products: ${error.message}")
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
        productSaleAdapter.getFilter(filterList)
    }

    private fun openModal(p: Product){
        val inflater = LayoutInflater.from(globalContext)
        val v = inflater.inflate(R.layout.dialog_show_image, null)
        val btnClose = v.findViewById<Button>(R.id.btnClose)
        val imageViewProduct = v.findViewById<ImageView>(R.id.imageViewProduct)
        Picasso.get().setIndicatorsEnabled(true)
        Picasso.get().load(p.productPath)
//            .memoryPolicy(MemoryPolicy.NO_CACHE,MemoryPolicy.NO_STORE)
//            .networkPolicy(NetworkPolicy.NO_CACHE, NetworkPolicy.NO_STORE)
//            .fit()
            .into(imageViewProduct)
        val addDialog = AlertDialog.Builder(globalContext)
        addDialog.setView(v)
        addDialog.setTitle(p.productSaleName)
        val dialog: AlertDialog = addDialog.create()
        dialog.show()
        btnClose.setOnClickListener{
            dialog.dismiss()
        }
    }

    private fun validateSale(): Boolean {
        // Validar que haya al menos un producto seleccionado
        if (list.none { it.quantity > 0 }) {
            Toast.makeText(globalContext, "Debe seleccionar al menos un producto", Toast.LENGTH_SHORT).show()
            return false
        }

        // Validar que todos los productos tengan precio válido
        val invalidPrices = list.filter { it.quantity > 0 && it.priceSale <= 0 }
        if (invalidPrices.isNotEmpty()) {
            Toast.makeText(globalContext, "Hay productos con precios inválidos", Toast.LENGTH_SHORT).show()
            return false
        }

        // Validar que no se exceda el stock disponible
        val exceedingStock = list.filter { it.exceedsStock(it.quantity) }
        if (exceedingStock.isNotEmpty()) {
            Toast.makeText(globalContext, "La cantidad excede el stock disponible", Toast.LENGTH_SHORT).show()
            return false
        }

        // Validar que el cliente esté seleccionado
        if (person.personID <= 0) {
            Toast.makeText(globalContext, "Debe seleccionar un cliente", Toast.LENGTH_SHORT).show()
            return false
        }

        // Validar que el almacén esté seleccionado
        if (warehouse.warehouseID <= 0) {
            Toast.makeText(globalContext, "Debe seleccionar un almacén", Toast.LENGTH_SHORT).show()
            return false
        }

        // Validar que el tipo de entrega esté seleccionado
        if (autoCompletePhysicalDistribution.text.isNullOrEmpty()) {
            Toast.makeText(globalContext, "Debe seleccionar el tipo de entrega", Toast.LENGTH_SHORT).show()
            return false
        }

        // Validar que el tipo de documento esté seleccionado
        if (autoCompleteDocumentType.text.isNullOrEmpty()) {
            Toast.makeText(globalContext, "Debe seleccionar el tipo de documento", Toast.LENGTH_SHORT).show()
            return false
        }

        // Validar que solo se puedan generar facturas si el cliente tiene DNI
        if (autoCompleteDocumentType.text.toString() == "FACTURA" && person.documentTypeDisplay != "RUC") {
            Toast.makeText(globalContext, "Solo se puede emitir factura a clientes con RUC", Toast.LENGTH_SHORT).show()
            return false
        }

        // Validar que el monto pagado coincida con el total
        val totalSale = textViewTotal.text.toString().toDoubleOrNull() ?: 0.0
        val totalPaid = textViewSubtotal.text.toString().toDoubleOrNull() ?: 0.0
        if (totalSale != totalPaid) {
            Toast.makeText(globalContext, "El monto pagado debe ser igual al total de la venta", Toast.LENGTH_SHORT).show()
            return false
        }

        return true
    }

    private fun showLoading() {
        loadingLayout.visibility = View.VISIBLE
        dialogClose.isEnabled = false
        dialogSave.isEnabled = false
    }

    private fun hideLoading() {
        loadingLayout.visibility = View.GONE
        dialogClose.isEnabled = true
        dialogSave.isEnabled = true
    }

    private fun registerRestDispatch() {
        if (!validateSale()) return

        when(autoCompletePhysicalDistribution.text.toString()) {
            "TIRAS" -> operation.physicalDistribution = "01"
            "SUELTAS" -> operation.physicalDistribution = "02"
            "NO APLICA" -> operation.physicalDistribution = "NA"
        }
        when(autoCompleteDocumentType.text.toString()) {
            "TICKET" -> operation.documentType = "01"
            "BOLETA" -> operation.documentType = "02"
            "FACTURA" -> operation.documentType = "03"
        }

        operation.clientID = person.personID
        operation.warehouseID = warehouse.warehouseID
        operation.paymentMethods = paymentMethodList

        list.forEach {
            if(it.quantity > 0) {
                val detail = Operation.OperationDetail().apply {
                    productTariffID = it.productTariffID
                    price = it.priceSale
                    quantity = it.quantity
                }
                operation.details.add(detail)
            }
        }

        if (operation.userID > 0) {
            showLoading()
            isProcessing = true
            sendApiDispatch(operation.operationID)
        } else {
            Toast.makeText(globalContext, "Verificar usuario", Toast.LENGTH_LONG).show()
        }
    }

    private fun sendApiDispatch(id: Int) {
        val apiInterface = UserApiService.create(requireContext()).sendDispatchData(operation)
        apiInterface.enqueue(object : Callback<Operation> {
            override fun onResponse(call: Call<Operation>, response: Response<Operation>) {
                hideLoading()
                isProcessing = false
                
                if (response.body() != null) {
                    operation = response.body()!!
                    val bundle = arguments
                    bundle!!.putString("operationID", operation.operationID.toString())

                    val documentType = autoCompleteDocumentType.text.toString()
                    when {
                        documentType == "TICKET" -> {
                            findNavController().navigate(R.id.action_saleFragment_to_printActivity, bundle)
                        }
                        operation.pseSent -> {
                            findNavController().navigate(R.id.action_saleFragment_to_printActivity, bundle)
                        }
                        else -> {
                            Toast.makeText(globalContext, operation.messageStatus, Toast.LENGTH_LONG).show()
                            findNavController().navigate(R.id.action_saleFragment_to_saleRealizedFragment, bundle)
                        }
                    }
                    currentDialog.dismiss()
                } else {
                    Toast.makeText(globalContext, "Error al procesar la venta", Toast.LENGTH_LONG).show()
                }
            }

            override fun onFailure(call: Call<Operation>, t: Throwable) {
                hideLoading()
                isProcessing = false
                Log.e("SaleFragment", "Error en sendApiDispatch: ${t.message}")
                Toast.makeText(globalContext, "Error de conexión: ${t.message}", Toast.LENGTH_LONG).show()
            }
        })
    }

    private fun addInfo() {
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
        loadingLayout = v.findViewById(R.id.loadingLayout)
        dialogClose = v.findViewById(R.id.dialog_close)
        dialogSave = v.findViewById(R.id.dialog_terminate)
        loadDocumentType()
        loadPhysicalDistribution()
        val editTextMethodPrice = v.findViewById<TextInputEditText>(R.id.editTextMethodPrice)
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
        if (paymentMethodList.isEmpty()){
            val total: String = textViewTotal.text.toString()
            editTextMethodPrice.setText(total)
            editTextMethodPrice.setSelection(editTextMethodPrice.text?.length ?: 0)
        }

        // Restaurar pagos existentes si hay alguno
        restorePaymentMethods()

        buttonAddPayment.setOnClickListener {
            if (editTextMethodPrice.text.toString().isNotEmpty()){
                var selectedItem = "cash"
                val value = autoCompleteMethodName.text.toString()
                val amount = editTextMethodPrice.text.toString().toDouble()

                when (value) {
                    "CONTADO" -> selectedItem = "cash"
                    "YAPE" -> selectedItem = "yape"
                    "BCP - DEPOSITO" -> selectedItem = "bcp"
                    "CREDITO" -> selectedItem = "credit"
                    "VENTAS SUNAT" -> selectedItem = "sunat_sales"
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
//                        updateFirebaseItem(item)
//                        recyclerViewProductStore.adapter?.notifyDataSetChanged()
                        recyclerViewProductStore.adapter?.notifyItemChanged(item.positionInAdapter)
                    }
                }

                btnMinus.setOnClickListener {
                    if (item.quantity >= 1) {
                        item.quantity -= 1
                        textViewQuantity.text = item.quantity.toString()
                        updateTotal()
//                        updateFirebaseItem(item)
//                        recyclerViewProductStore.adapter?.notifyDataSetChanged()
                        recyclerViewProductStore.adapter?.notifyItemChanged(item.positionInAdapter)
                    }

                }
            }

        }

        val addDialog = AlertDialog.Builder(globalContext)
        addDialog.setView(v)
        addDialog.setTitle("RESUMEN DE VENTA")
        addDialog.setCancelable(false)

        currentDialog = addDialog.create()
        currentDialog.show()

        dialogClose.setOnClickListener {
            if (!isProcessing) {
                currentDialog.dismiss()
            }
        }

        dialogSave.setOnClickListener {
            if (isProcessing) return@setOnClickListener
            registerRestDispatch()
        }
    }

    private fun removePaymentMethodItem(view: View) {
        layoutPaymentList.removeView(view)
    }

    private fun restorePaymentMethods() {
        // Limpiar el layout antes de restaurar (por si acaso hay views residuales)
        layoutPaymentList.removeAllViews()
        
        // Restaurar cada pago existente en paymentMethodList
        paymentMethodList.forEach { (key, amount) ->
            val inflaterMethod = LayoutInflater.from(globalContext)
            val viewMethod = inflaterMethod.inflate(R.layout.item_payment_method, null)

            val textViewPaymentMethodName = viewMethod.findViewById<TextView>(R.id.textViewPaymentMethodName)
            val textViewPaymentMethodPrice = viewMethod.findViewById<TextView>(R.id.textViewPaymentMethodPrice)
            val btnRemove = viewMethod.findViewById<Button>(R.id.buttonRemovePaymentMethodItem)

            // Convertir la clave del mapa al nombre de visualización
            val displayName = when (key) {
                "cash" -> "CONTADO"
                "yape" -> "YAPE"
                "bcp" -> "BCP - DEPOSITO"
                "credit" -> "CREDITO"
                "sunat_sales" -> "VENTAS SUNAT"
                else -> key
            }

            textViewPaymentMethodName.text = displayName
            textViewPaymentMethodPrice.text = "S/ $amount"

            // Configurar el listener de eliminación
            btnRemove.setOnClickListener {
                removePaymentMethodItem(viewMethod)
                paymentMethodList.remove(key)
                updatePaymentMethodTotal()
            }

            layoutPaymentList.addView(viewMethod)
        }
        
        // Actualizar el total después de restaurar
        updatePaymentMethodTotal()
    }

    private fun updatePaymentMethodTotal() {
        var total = 0.0
        paymentMethodList.forEach { (_, value) ->
            total += value
        }
        val totalF1:Double = String.format("%.2f", total).toDouble()
        textViewSubtotal.text = totalF1.toString()
        if(this::textViewDialogSubtotal.isInitialized){
            textViewDialogSubtotal.text = totalF1.toString()
        }
    }

    private fun View.closeKeyBoard(inputMethodManager: InputMethodManager) {
        inputMethodManager.hideSoftInputFromWindow(windowToken, 0)
    }
}