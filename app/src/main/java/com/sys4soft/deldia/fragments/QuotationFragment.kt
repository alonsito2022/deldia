package com.sys4soft.deldia.fragments

import kotlin.math.roundToInt
import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.KeyEvent
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.widget.*
import androidx.appcompat.widget.SwitchCompat
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.sys4soft.deldia.R
import com.sys4soft.deldia.adapter.ProductQuotationAdapter
import com.sys4soft.deldia.localdatabase.Preference
import com.sys4soft.deldia.models.Operation
import com.sys4soft.deldia.models.Product
import com.sys4soft.deldia.models.Warehouse
import com.sys4soft.deldia.models.Person
import com.sys4soft.deldia.retrofit.UserApiService
import com.sys4soft.deldia.utils.addKeyboardVisibilityListener
import com.google.android.material.button.MaterialButton
import com.google.gson.Gson
import com.squareup.picasso.Picasso
import io.reactivex.android.schedulers.AndroidSchedulers
import io.reactivex.schedulers.Schedulers
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.util.*
import kotlin.collections.ArrayList


class QuotationFragment : Fragment() {

    companion object {
        private const val ALL_BRANDS_FILTER = "Todas las marcas"
    }

    private lateinit var textViewClientNames: TextView
    private lateinit var textViewClientAddress: TextView
    private lateinit var searchViewProduct: SearchView
    private lateinit var spinnerBrandFilter: Spinner
    private lateinit var recyclerViewProductStore: RecyclerView
    private lateinit var productQuotationAdapter: ProductQuotationAdapter
    private lateinit var buttonSummary: MaterialButton

    private lateinit var textViewTotal: TextView
    private lateinit var textViewTotalFree: TextView
    private lateinit var textViewItems: TextView

    private lateinit var textViewDialogTotal: TextView
    private lateinit var textViewDialogTotalFree: TextView
    private lateinit var textViewDialogItems: TextView
    private lateinit var autoCompletePhysicalDistribution: AutoCompleteTextView

    private lateinit var switchShowImages: SwitchCompat
    private lateinit var buttonRefresh: Button

    private var globalContext: Context? = null

    private var warehouse: Warehouse = Warehouse()
    private var person: Person = Person()
    private var operation: Operation = Operation()
    private var list = arrayListOf<Product>()
    private lateinit var preference: Preference

    private lateinit var layoutListItem: LinearLayout

    private lateinit var loadingLayout: FrameLayout
    private lateinit var loadingProductsLayout: FrameLayout
    private var hasLoadedProducts = false
    private val backupHandler = Handler(Looper.getMainLooper())
    private var pendingBackupRunnable: Runnable? = null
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

        // Restaurar estado guardado si existe
        savedInstanceState?.let { savedState ->
            restoreQuotationState(savedState)
        } ?: run {
            // Inicializar datos básicos primero
            initializeData(arguments)
            
            // El backup (SharedPreferences) solo conserva lo que el usuario digitó: cantidades y
            // tipo de precio. Precios, tarifa y stock pueden haber cambiado en el backend desde que
            // se guardó (p. ej. un precio mayorista que antes venía en 0), así que siempre se
            // vuelven a pedir; loadProductStoreInWarehouse mezcla lo digitado con lo nuevo.
            restoreFromBackup()
            loadProductStoreInWarehouse()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        saveQuotationState(outState)
    }

    // adjustResize (configurado a nivel de Activity) hace que la ventana se redimensione al
    // aparecer el teclado; eso obliga al RecyclerView a recalcular su layout y, en el proceso,
    // la fila enfocada pierde el foco (confirmado con logs: el foco pasa a null, no a otra vista).
    // adjustPan evita ese resize: el teclado se superpone en vez de achicar el contenido.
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
        // Si había un backup pendiente por el debounce, se vuelca ya mismo en vez de perderse.
        pendingBackupRunnable?.let {
            backupHandler.removeCallbacks(it)
            saveStateToBundleNow()
        }
        pendingBackupRunnable = null
        super.onDestroyView()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.fragment_quotation, container, false)
    }

    private fun setupUI(view: View) {
        textViewClientNames = view.findViewById(R.id.textViewClientNames)
        textViewClientAddress = view.findViewById(R.id.textViewClientAddress)
        textViewTotal = view.findViewById(R.id.textViewTotal)
        textViewTotalFree = view.findViewById(R.id.textViewTotalFree)
        textViewItems = view.findViewById(R.id.textViewItems)
        buttonSummary = view.findViewById(R.id.buttonSummary)
        buttonRefresh = view.findViewById(R.id.buttonRefresh)
        switchShowImages = view.findViewById(R.id.switchShowImages)
        searchViewProduct = view.findViewById(R.id.searchViewProduct)
        recyclerViewProductStore = view.findViewById(R.id.recyclerViewProductStore)

        textViewClientNames.text = person.fullName
        textViewClientAddress.text = person.address

        setupRecyclerView()
        setupSearchView()
        setupListeners()
    }
    private fun setupRecyclerView() {
        recyclerViewProductStore.layoutManager = LinearLayoutManager(requireContext())
        recyclerViewProductStore.setHasFixedSize(true)
        productQuotationAdapter = ProductQuotationAdapter(list).apply {
            setOnQuantityChangeListener(object : ProductQuotationAdapter.OnQuantityChangeListener {
                override fun onQuantityChanged(id: Int, quantity: String) {
                    updateProductQuantity(id, quantity)
                }
                override fun onItemClick(id: Int) {
                    list.find { it.productID == id }?.let { openModal(it) }
                }
            })
        }
        recyclerViewProductStore.adapter = productQuotationAdapter
    }
    private fun setupSearchView() {
        searchViewProduct.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean = false
            override fun onQueryTextChange(newText: String?): Boolean {
                filterProducts(newText)
                return true
            }
        })
    }
    private fun setupListeners() {
        switchShowImages.setOnCheckedChangeListener { _, isChecked ->
            list.forEach { it.showImage = isChecked }
            recyclerViewProductStore.adapter?.notifyDataSetChanged()
        }
        buttonRefresh.setOnClickListener { loadProductStoreInWarehouse() }
        buttonSummary.setOnClickListener { showSummaryDialog() }
    }
    private fun updateProductQuantity(id: Int, quantity: String) {
        list.find { it.productID == id }?.let { product ->
            val newQuantity = quantity.toIntOrNull()?.takeIf { it <= product.stock } ?: 0
            product.quantity = newQuantity
            product.subtotal = newQuantity * product.priceSale
            updateTotal()
        }
    }
    private fun filterProducts(query: String?) {
        val filteredList = list.filter {
            it.productSaleName.contains(query ?: "", ignoreCase = true) ||
                    it.productCode.toString().contains(query ?: "")
        } as ArrayList<Product>
        productQuotationAdapter.getFilter(filteredList)
    }
    private fun showSummaryDialog() {
        if (list.none { it.quantity > 0 }) {
            Toast.makeText(requireContext(), "No hay productos en la cotización.", Toast.LENGTH_SHORT).show()
            return
        }
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_confirm_quotation, null)
        val dialog = AlertDialog.Builder(requireContext()).setView(dialogView).setTitle("Resumen de Preventa").create()

        val btnClose = dialogView.findViewById<Button>(R.id.dialog_close)
        val btnSave = dialogView.findViewById<Button>(R.id.dialog_save)
        btnClose.setOnClickListener { dialog.dismiss() }
        btnSave.setOnClickListener {
            if (textViewTotal.text.toString().toDoubleOrNull() ?: 0.0 > 0) {
                registerQuotation()
                Toast.makeText(requireContext(), "Cotización registrada.", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(requireContext(), "Verificar cotización.", Toast.LENGTH_SHORT).show()
            }
            dialog.dismiss()
        }
        dialog.show()
    }
    private fun registerQuotation() {
        operation.apply {
            clientID = person.personID
            warehouseID = warehouse.warehouseID
            documentType = "05"
            details = list.filter { it.quantity > 0 }.map {
                Operation.OperationDetail(it.productTariffID, it.priceSale, it.quantity)
            }.toMutableList()
        }
        sendApiQuotation()
    }
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
//        setupUI(view)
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

        switchShowImages = view.findViewById(R.id.switchShowImages)
        switchShowImages.setOnCheckedChangeListener { _, isChecked ->
            list.forEach { item ->item.showImage=isChecked}
            recyclerViewProductStore.adapter?.notifyDataSetChanged()
        }

        textViewClientNames = view.findViewById(R.id.textViewClientNames)
        textViewClientAddress = view.findViewById(R.id.textViewClientAddress)
        textViewClientNames.text = person.fullName
        textViewClientAddress.text = person.address
        recyclerViewProductStore = view.findViewById(R.id.recyclerViewProductStore)
        recyclerViewProductStore.layoutManager = LinearLayoutManager(globalContext)
        recyclerViewProductStore.setHasFixedSize(true)
        loadingProductsLayout = view.findViewById(R.id.loadingProductsLayout)
        // Si la lista ya viene poblada (restaurada desde bundle/backup), no hay nada que esperar.
        if (list.isNotEmpty()) hasLoadedProducts = true
        loadingProductsLayout.visibility = if (hasLoadedProducts) View.GONE else View.VISIBLE

        val userRoleName = preference.getData("userRoleName")
        val canSelectWholesalePrice = userRoleName.equals("PREVENTISTA_MAYORISTA", ignoreCase = true) ||
                userRoleName.equals("REPARTIDOR", ignoreCase = true)
        productQuotationAdapter = ProductQuotationAdapter(list, canSelectWholesalePrice)

        // Si hay estado guardado, restaurar la UI
        savedInstanceState?.let { savedState ->
            restoreUIState()
        }
        productQuotationAdapter.setOnQuantityChangeListener(object : ProductQuotationAdapter.OnQuantityChangeListener{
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
                    
                    // Guardar estado automáticamente cuando cambia la cantidad
                    saveStateToBundle()
                }
            }
            override fun onItemClick(id: Int) {
                val pos = list.indexOfFirst { it.productID == id }
                openModal(list[pos])
            }
        })

        recyclerViewProductStore.adapter= productQuotationAdapter
        textViewTotal = view.findViewById(R.id.textViewTotal)
        textViewTotalFree = view.findViewById(R.id.textViewTotalFree)
        buttonRefresh = view.findViewById(R.id.buttonRefresh)
        buttonRefresh.setOnClickListener {
            loadProductStoreInWarehouse()
        }
        textViewItems = view.findViewById(R.id.textViewItems)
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
        // Cubre el caso en que la lista ya venga poblada (restaurada) al momento de crear la vista;
        // si se está cargando desde red, loadProductStoreInWarehouse() la vuelve a poblar al llegar la respuesta.
        setupBrandFilter()

        buttonSummary = view.findViewById(R.id.buttonSummary)
        buttonSummary.setOnClickListener {
            addInfo()
            updateTotal()
        }
    }

    private fun saveQuotationState(outState: Bundle) {
        try {
            // Guardar datos del cliente
            outState.putInt("userID", operation.userID)
            outState.putInt("personID", person.personID)
            outState.putString("personFullName", person.fullName)
            outState.putString("personAddress", person.address)
            outState.putString("personDocumentNumber", person.documentNumber)
            outState.putString("personDocumentType", person.documentType)
            outState.putString("physicalDistribution", person.physicalDistribution)
            outState.putString("physicalDistributionDisplay", person.physicalDistributionDisplay)
            outState.putString("routeDate", operation.routeDate)
            
            // Guardar datos del almacén
            outState.putInt("warehouseID", warehouse.warehouseID)
            outState.putString("warehouseName", warehouse.warehouseName)
            
            // Guardar lista de productos del pedido
            val gson = Gson()
            val productsJson = gson.toJson(list)
            outState.putString("quotationProducts", productsJson)
            
            Log.d("QuotationFragment", "Estado del pedido guardado: ${list.size} productos")
        } catch (e: Exception) {
            Log.e("QuotationFragment", "Error al guardar estado: ${e.message}")
        }
    }

    private fun restoreQuotationState(savedState: Bundle) {
        try {
            // Restaurar datos del cliente
            operation.userID = savedState.getInt("userID")
            person.apply {
                personID = savedState.getInt("personID")
                fullName = savedState.getString("personFullName", "")
                address = savedState.getString("personAddress", "")
                documentNumber = savedState.getString("personDocumentNumber", "")
                documentType = savedState.getString("personDocumentType", "")
                physicalDistribution = savedState.getString("physicalDistribution", "")
                physicalDistributionDisplay = savedState.getString("physicalDistributionDisplay", "")
            }
            operation.routeDate = savedState.getString("routeDate", "")
            
            // Restaurar datos del almacén
            warehouse.apply {
                warehouseID = savedState.getInt("warehouseID")
                warehouseName = savedState.getString("warehouseName", "")
            }
            
            // Restaurar lista de productos del pedido
            val productsJson = savedState.getString("quotationProducts", "")
            if (productsJson.isNotEmpty()) {
                val gson = Gson()
                val restoredProducts = gson.fromJson(productsJson, Array<Product>::class.java).toList()
                list.clear()
                list.addAll(restoredProducts)
                
                Log.d("QuotationFragment", "Estado del pedido restaurado: ${list.size} productos")
            } else {
                // Si no hay productos guardados, cargar desde la API
                loadProductStoreInWarehouse()
            }
        } catch (e: Exception) {
            Log.e("QuotationFragment", "Error al restaurar estado: ${e.message}")
            // En caso de error, inicializar normalmente
            initializeData(arguments)
            loadProductStoreInWarehouse()
        }
    }

    private fun restoreUIState() {
        try {
            // Actualizar la UI con los datos restaurados
            textViewClientNames.text = person.fullName
            textViewClientAddress.text = person.address
            
            // Configurar el adapter con la lista restaurada
            recyclerViewProductStore.adapter = productQuotationAdapter
            
            // Actualizar totales
            updateTotal()
            
            Log.d("QuotationFragment", "UI restaurada con ${list.size} productos")
        } catch (e: Exception) {
            Log.e("QuotationFragment", "Error al restaurar UI: ${e.message}")
        }
    }

    // Se llama en cada tecla presionada en la cantidad; serializar la lista completa y escribirla
    // a SharedPreferences en cada dígito es trabajo de sobra para el hilo principal y contribuía
    // a que el teclado se cierre solo mientras se escribe. Se posterga (debounce) para que solo
    // se ejecute una vez que el usuario deja de escribir un momento.
    private fun saveStateToBundle() {
        pendingBackupRunnable?.let { backupHandler.removeCallbacks(it) }
        val runnable = Runnable { saveStateToBundleNow() }
        pendingBackupRunnable = runnable
        backupHandler.postDelayed(runnable, 400)
    }

    private fun saveStateToBundleNow() {
        try {
            // Guardar estado en SharedPreferences como respaldo adicional
            val gson = Gson()
            val productsJson = gson.toJson(list)
            preference.saveData("quotation_backup", productsJson)
            preference.saveData("quotation_client", person.fullName)

            Log.d("QuotationFragment", "Estado guardado en backup: ${list.size} productos")
        } catch (e: Exception) {
            Log.e("QuotationFragment", "Error al guardar backup: ${e.message}")
        }
    }

    private fun restoreFromBackup(): Boolean {
        try {
            val backupJson = preference.getData("quotation_backup")
            val backupClient = preference.getData("quotation_client")
            
            // Verificar si hay backup y si coincide con el cliente actual
            if (backupJson.isNotEmpty() && backupClient.isNotEmpty() && backupClient == person.fullName) {
                val gson = Gson()
                val restoredProducts = gson.fromJson(backupJson, Array<Product>::class.java).toList()
                
                // Restaurar productos
                list.clear()
                list.addAll(restoredProducts)
                
                Log.d("QuotationFragment", "Estado restaurado desde backup: ${list.size} productos para $backupClient")
                return true
            } else {
                Log.d("QuotationFragment", "No hay backup válido o cliente diferente. Backup client: '$backupClient', Current client: '${person.fullName}'")
            }
        } catch (e: Exception) {
            Log.e("QuotationFragment", "Error al restaurar desde backup: ${e.message}")
        }
        return false
    }

    private fun clearBackup() {
        try {
            preference.saveData("quotation_backup", "")
            preference.saveData("quotation_client", "")
            Log.d("QuotationFragment", "Backup limpiado después de envío exitoso")
        } catch (e: Exception) {
            Log.e("QuotationFragment", "Error al limpiar backup: ${e.message}")
        }
    }

    private fun initializeData(bundle: Bundle?) {
        bundle?.let {
            operation.userID = it.getInt("userID")
            // El almacén de preventa se administra por ruta (Gang.quotation_warehouse) y puede
            // diferir del almacén de autoventa, así que se toma de preferencias (guardado al
            // iniciar sesión) en vez del vehicleID que trae el bundle.
            warehouse.apply {
                warehouseID = preference.getData("quotationWarehouseID").toIntOrNull()
                    ?: it.getInt("vehicleID")
                warehouseName = preference.getData("quotationWarehouseName").ifBlank {
                    it.getString("vehicleLicensePlate", "")
                }
            }
            person.apply {
                personID = it.getInt("personID")
                fullName = it.getString("personFullName", "")
                address = it.getString("personAddress", "")
                documentNumber = it.getString("personDocumentNumber", "")
                documentType = it.getString("personDocumentType", "")
                physicalDistribution = it.getString("physicalDistribution", "")
                physicalDistributionDisplay = it.getString("physicalDistributionDisplay", "")
            }
            operation.routeDate = it.getString("routeDate", "")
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
        
        // Permitir selección (habilitar el campo)
        autoCompletePhysicalDistribution.isEnabled = true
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
            textViewDialogTotalFree.text = totalFreeF1.toString()
            textViewDialogTotal.text = totalF1.toString()
            textViewDialogItems.text = counter.toString()
        }
    }

    private fun loadProductStoreInWarehouse() {
        if (::loadingProductsLayout.isInitialized) {
            loadingProductsLayout.visibility = View.VISIBLE
        }
        warehouse.userID = operation.userID
        UserApiService.create(requireContext()).getStockInWarehouse(warehouse)
            .subscribeOn(Schedulers.io())
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe({ responseData ->
                responseData?.let {
                    // Lo que ya se digitó (restaurado del backup) se conserva sobre los datos frescos.
                    val previousByID = list.filter { p -> p.quantity > 0 || p.isWholesaleSelected }
                        .associateBy { p -> p.productID }
                    it.forEach { product ->
                        product.priceStandard = product.priceSale
                        previousByID[product.productID]?.let { previous ->
                            product.isWholesaleSelected = previous.isWholesaleSelected && product.priceWholesale > 0
                            if (product.isWholesaleSelected) product.priceSale = product.priceWholesale
                            if (previous.quantity <= product.stock) {
                                product.quantity = previous.quantity
                                product.subtotal = ((product.quantity * product.priceSale) * 100.0).roundToInt() / 100.0
                            }
                        }
                    }
                    list.clear()
                    list.addAll(it)
                    hasLoadedProducts = true
                    // Forzar el re-bind aunque el filtro (búsqueda/marca) no haya cambiado: la lista
                    // pudo venir restaurada del backup y ahora trae objetos nuevos.
                    lastFilterKey = null
                    setupBrandFilter()
                    applyFilters()
                    if (this::textViewTotal.isInitialized) updateTotal()
                }
                if (::loadingProductsLayout.isInitialized) {
                    loadingProductsLayout.visibility = View.GONE
                }
            }, { error ->
                Log.e("QuotationFragment", "Error loading products: ${error.message}")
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
                    product.productCode.contains(query)
            val matchesBrand = selectedBrand == ALL_BRANDS_FILTER || product.productBrandName == selectedBrand
            matchesQuery && matchesBrand
        } as ArrayList<Product>

        // Evita el falso "sin resultados" mientras la carga inicial todavía está en curso.
        if (filterList.isEmpty() && hasLoadedProducts) {
            Toast.makeText(globalContext, "No se encontraron productos", Toast.LENGTH_LONG).show()
        }
        productQuotationAdapter.getFilter(filterList)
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
        dialogSave.isEnabled = false
    }

    private fun hideLoading() {
        loadingLayout.visibility = View.GONE
        dialogClose.isEnabled = true
        dialogSave.isEnabled = true
    }

    private fun addInfo(){
        val inflater = LayoutInflater.from(globalContext)
        val v = inflater.inflate(R.layout.dialog_confirm_quotation, null)
        layoutListItem = v.findViewById(R.id.layoutList)
        textViewDialogTotal = v.findViewById(R.id.textViewDialogTotal)
        textViewDialogTotalFree = v.findViewById(R.id.textViewDialogTotalFree)
        textViewDialogItems = v.findViewById(R.id.textViewDialogItems)
        autoCompletePhysicalDistribution = v.findViewById(R.id.autoCompletePhysicalDistribution)
        loadingLayout = v.findViewById(R.id.loadingLayout)
        loadPhysicalDistribution()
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
//                    updateFirebaseItem(item)
                    recyclerViewProductStore.adapter?.notifyItemChanged(item.positionInAdapter)

                }

                btnPlus.setOnClickListener {
                    if (item.quantity < item.stock) {
                        item.quantity += 1
                        textViewQuantity.text = item.quantity.toString()
                        updateTotal()
//                    updateFirebaseItem(item)
                        recyclerViewProductStore.adapter?.notifyItemChanged(item.positionInAdapter)
                    }

                }

                btnMinus.setOnClickListener {
                    if (item.quantity >= 1) {
                        item.quantity -= 1
                        textViewQuantity.text = item.quantity.toString()
                        updateTotal()
//                        updateFirebaseItem(item)
                        recyclerViewProductStore.adapter?.notifyItemChanged(item.positionInAdapter)
                    }

                }
            }

        }

        dialogClose = v.findViewById(R.id.dialog_close)
        dialogSave = v.findViewById(R.id.dialog_save)

        val addDialog = AlertDialog.Builder(globalContext)
        addDialog.setView(v)
        addDialog.setTitle("RESUMEN DE PREVENTA")
        addDialog.setCancelable(false)

        currentDialog = addDialog.create()
        currentDialog.show()

        dialogClose.setOnClickListener{
            if (!isProcessing) {
                currentDialog.dismiss()
            }
        }

        dialogSave.setOnClickListener{
            if (isProcessing) return@setOnClickListener

            val totalSale = textViewTotal.text.toString().toDouble()
            if (totalSale >= 0) {
                isProcessing = true
                showLoading()
                registerRestQuotation()
            } else {
                Toast.makeText(globalContext, "Verificar cotización.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun validateQuotation(): Boolean {
        // Validar que haya al menos un producto seleccionado
        if (list.none { it.quantity > 0 }) {
            Toast.makeText(globalContext, "Debe seleccionar al menos un producto", Toast.LENGTH_SHORT).show()
            return false
        }

        // Validar que todos los productos tengan precio válido
        val invalidPrices = list.filter { it.quantity > 0 && it.priceSale < 0 }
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

        return true
    }

    private fun registerRestQuotation(){
        if (!validateQuotation()) {
            return
        }

        when(autoCompletePhysicalDistribution.text.toString()){
            "TIRAS"->operation.physicalDistribution="01"
            "SUELTAS"->operation.physicalDistribution="02"
            "NO APLICA"->operation.physicalDistribution="NA"
        }

        operation.clientID = person.personID
        operation.warehouseID = warehouse.warehouseID
        operation.documentType = "05"

        list.forEach {
            if(it.quantity>0){
                val detail: Operation.OperationDetail = Operation.OperationDetail()
                detail.productTariffID = it.productTariffID
                detail.price = it.priceSale
                detail.quantity = it.quantity

                operation.details.add(detail)
            }
        }
        if (operation.userID>0)
            sendApiQuotation()
        else
            Toast.makeText(globalContext, "Verificar user", Toast.LENGTH_LONG).show()

    }

    private fun sendApiQuotation(){
        val apiInterface = UserApiService.create(requireContext()).sendQuotationData(operation)
        apiInterface.enqueue(object : Callback<Operation>{
            override fun onResponse(call: Call<Operation>, response: Response<Operation>) {
                if (response.isSuccessful && response.body() != null) {
                    // Respuesta exitosa
                    operation = response.body()!!
                    val bundle = arguments

                    bundle!!.putInt("userID", operation.userID)
                    bundle.putInt("vehicleID", warehouse.warehouseID)
                    
                    // Limpiar backup después de envío exitoso
                    clearBackup()
                    
                    currentDialog.dismiss()
                    findNavController().navigate(R.id.action_quotationFragment_to_saleRealizedFragment, bundle)
                } else {
                    // Manejar errores HTTP (403, 400, etc.)
                    hideLoading()
                    isProcessing = false

                    try {
                        var errorMessage = "Error al procesar la preventa"
                        val errorBody = response.errorBody()?.string()
                        if (!errorBody.isNullOrEmpty()) {
                            val gson = Gson()
                            if (errorBody.trim().startsWith("{")) {
                                // Caso JSON válido
                                val errorResponse = gson.fromJson(errorBody, Map::class.java)
                                errorMessage = errorResponse["detail"] as? String ?: errorMessage
                            } else {
                                // Caso string plano
                                errorMessage = errorBody.replace("\"", "")
                            }
                            Toast.makeText(globalContext, errorMessage, Toast.LENGTH_LONG).show()
                        }
                    } catch (e: Exception) {
                        Toast.makeText(globalContext, "Error al procesar la preventa", Toast.LENGTH_LONG).show()
                    }
                }
            }

            override fun onFailure(call: Call<Operation>, t: Throwable) {
                hideLoading()
                isProcessing = false
                Toast.makeText(globalContext, "Error de conexión: ${t.message}", Toast.LENGTH_LONG).show()
            }
        })
    }


}