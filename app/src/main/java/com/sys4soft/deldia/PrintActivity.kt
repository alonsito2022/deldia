package com.sys4soft.deldia
import android.Manifest
import android.app.Activity
import android.app.Dialog
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import com.google.android.material.navigation.NavigationView
import com.google.android.material.bottomnavigation.BottomNavigationView
import android.graphics.drawable.GradientDrawable
import com.sys4soft.deldia.adapter.BluetoothDeviceAdapter
import com.sys4soft.deldia.localdatabase.Preference
import com.sys4soft.deldia.models.BluetoothDeviceInfo
import com.sys4soft.deldia.models.Operation
import com.sys4soft.deldia.pdf.Ticket
import com.sys4soft.deldia.retrofit.UserApiService
import com.sys4soft.deldia.web.PrinterCommands
import com.google.android.material.floatingactionbutton.FloatingActionButton
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.text.DecimalFormat
import java.util.*


class PrintActivity : AppCompatActivity() {
    private var bluetoothAdapter: BluetoothAdapter? = null
    private var bluetoothSocket: BluetoothSocket? = null
    private var outputStream: OutputStream? = null
    private lateinit var toolbar : Toolbar
    private lateinit var drawerLayout: DrawerLayout
    private lateinit var navView: NavigationView
    private lateinit var bottomNavigationView: BottomNavigationView
    private lateinit var toggle: ActionBarDrawerToggle
    private lateinit var fabPrintSettings: FloatingActionButton
    private lateinit var btnPrint: Button
    private lateinit var btnDownload: Button
    private lateinit var btnStartDiscovery: Button
    private lateinit var btnCancelDiscovery: Button
    private lateinit var btnClose: Button
    private lateinit var listViewPairedDevices: ListView
    private lateinit var textViewOperationPart1: TextView
    private lateinit var textViewOperationPart2: TextView
    private lateinit var textViewOperationPart3: TextView
    private lateinit var textViewOperationPart4: TextView
    private lateinit var textViewOperationPart5: TextView
    private lateinit var textViewOperationPart6: TextView
    private lateinit var textViewOperationPart7: TextView
    private lateinit var textViewOperationPart8: TextView
    private lateinit var tvPrinterName: TextView
    private lateinit var tvPrinterAddress: TextView
    private lateinit var tvPrinterStatus: TextView
    private lateinit var viewStatusDot: View
    private lateinit var progressBar: ProgressBar
    private lateinit var textViewNoDevicesFound: TextView

    private var mDevicesAdapter: BluetoothDeviceAdapter? = null

    private enum class PrinterConnectionState { NONE, CONNECTING, CONNECTED, NOT_FOUND, ERROR }

    private var operation: Operation = Operation()
    lateinit var preference: Preference

    private val dfZero: DecimalFormat = DecimalFormat("0.00")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_print)

        preference = Preference(applicationContext)

        val bundle = Bundle()
        bundle.putInt("userID", preference.getData("userID").toInt())
        bundle.putInt("vehicleID", preference.getData("vehicleID").toInt())
        bundle.putString("vehicleLicensePlate", preference.getData("vehicleLicensePlate"))

        toolbar = findViewById(R.id.toolbar)
        drawerLayout = findViewById(R.id.drawer_layout)
        navView = findViewById(R.id.nav_view)
        bottomNavigationView = findViewById(R.id.bottomNavigationView)
        setSupportActionBar(toolbar)
        
        // Configurar el ActionBarDrawerToggle para PrintActivity
        toggle = ActionBarDrawerToggle(this, drawerLayout, toolbar, R.string.open, R.string.close)
        drawerLayout.addDrawerListener(toggle)
        toggle.syncState()
        
        // Configurar el listener del NavigationView
        navView.setNavigationItemSelectedListener { menuItem ->
            when (menuItem.itemId) {
                R.id.clientFragment -> {
                    // Navegar a clientFragment
                    val intent = Intent(this, MainActivity::class.java)
                    intent.putExtra("GO_TO_CLIENTS", true)
                    startActivity(intent)
                    finish()
                }
                R.id.productFragment -> {
                    // Navegar a productFragment
                    val intent = Intent(this, MainActivity::class.java)
                    intent.putExtra("GO_TO_PRODUCTS", true)
                    startActivity(intent)
                    finish()
                }
                R.id.collectionSheetFragment -> {
                    // Navegar a collectionSheetFragment
                    val intent = Intent(this, MainActivity::class.java)
                    intent.putExtra("GO_TO_COLLECTION_SHEET", true)
                    startActivity(intent)
                    finish()
                }
                R.id.mapFragment -> {
                    // Navegar a mapFragment
                    val intent = Intent(this, MainActivity::class.java)
                    intent.putExtra("GO_TO_MAP", true)
                    startActivity(intent)
                    finish()
                }
                R.id.saleRealizedFragment -> {
                    // Navegar a saleRealizedFragment
                    val intent = Intent(this, MainActivity::class.java)
                    intent.putExtra("GO_TO_ORDERS", true)
                    startActivity(intent)
                    finish()
                }
                R.id.chartFragment -> {
                    // Navegar a chartFragment
                    val intent = Intent(this, MainActivity::class.java)
                    intent.putExtra("GO_TO_CHARTS", true)
                    startActivity(intent)
                    finish()
                }
                R.id.profileFragment -> {
                    // Navegar a profileFragment
                    val intent = Intent(this, MainActivity::class.java)
                    intent.putExtra("GO_TO_PROFILE", true)
                    startActivity(intent)
                    finish()
                }
                R.id.nav_logout -> {
                    // Cerrar sesión
                    preference.clearPreference()
                    finish()
                }
            }
            drawerLayout.closeDrawer(GravityCompat.START)
            true
        }
        
        // Configurar el BottomNavigationView
        bottomNavigationView.setOnItemSelectedListener { menuItem ->
            when (menuItem.itemId) {
                R.id.nav_collection_sheet -> {
                    // Navegar a collectionSheetFragment
                    val intent = Intent(this, MainActivity::class.java)
                    intent.putExtra("GO_TO_COLLECTION_SHEET", true)
                    startActivity(intent)
                    finish()
                }
                R.id.nav_map -> {
                    // Navegar a mapFragment
                    val intent = Intent(this, MainActivity::class.java)
                    intent.putExtra("GO_TO_MAP", true)
                    startActivity(intent)
                    finish()
                }
                R.id.nav_sales_realized -> {
                    // Navegar a saleRealizedFragment
                    val intent = Intent(this, MainActivity::class.java)
                    intent.putExtra("GO_TO_ORDERS", true)
                    startActivity(intent)
                    finish()
                }
                R.id.nav_products -> {
                    // Navegar a productFragment
                    val intent = Intent(this, MainActivity::class.java)
                    intent.putExtra("GO_TO_PRODUCTS", true)
                    startActivity(intent)
                    finish()
                }
            }
            true
        }
        textViewOperationPart1 = findViewById(R.id.textViewOperationPart1)
        textViewOperationPart2 = findViewById(R.id.textViewOperationPart2)
        textViewOperationPart3 = findViewById(R.id.textViewOperationPart3)
        textViewOperationPart4 = findViewById(R.id.textViewOperationPart4)
        textViewOperationPart5 = findViewById(R.id.textViewOperationPart5)
        textViewOperationPart6 = findViewById(R.id.textViewOperationPart6)
        textViewOperationPart7 = findViewById(R.id.textViewOperationPart7)
        textViewOperationPart8 = findViewById(R.id.textViewOperationPart8)
        tvPrinterName = findViewById(R.id.tvPrinterName)
        tvPrinterAddress = findViewById(R.id.tvPrinterAddress)
        tvPrinterStatus = findViewById(R.id.tvPrinterStatus)
        viewStatusDot = findViewById(R.id.viewStatusDot)
        progressBar = findViewById(R.id.progressBar)

        btnPrint = findViewById(R.id.btnPrint)
        btnPrint.setOnClickListener {printTicket()}
        btnDownload = findViewById(R.id.btnDownload)
        btnDownload.setOnClickListener {downloadTicket()}
        fabPrintSettings = findViewById(R.id.fabPrintSettings)
        fabPrintSettings.setOnClickListener {openModal()}

        btnStartDiscovery = findViewById(R.id.btnStartDiscovery)
        btnStartDiscovery.setOnClickListener {
            initDiscovery()
        }

        btnCancelDiscovery = findViewById(R.id.btnCancelDiscovery)
        btnCancelDiscovery.setOnClickListener {
            if (checkPermission()){
                bluetoothAdapter!!.cancelDiscovery()
            }else{
                requestPermissions()
            }
        }

        if(intent != null){
            val operationID: Int = intent.getStringExtra("operationID")!!.toInt()
            loadOperation(operationID)
        }


//        var filter = IntentFilter(BluetoothDevice.ACTION_FOUND)
//        registerReceiver(bluetoothScanBroadcastReceiver, filter)
//        filter = IntentFilter(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
//        registerReceiver(bluetoothScanBroadcastReceiver, filter)

        init()
        initBluetooth()



    }

    private fun initDiscovery(){
        if(preference.getData("printerName") == ""){
            Toast.makeText(applicationContext, "Seleccione dispositivo", Toast.LENGTH_LONG).show()

        }else{
            if (checkPermission()){

                if(bluetoothAdapter!!.isDiscovering)
                    bluetoothAdapter!!.cancelDiscovery()

                // Limpia cualquier conexión previa (p.ej. a otra impresora) antes de buscar/
                // conectar la actual, para que el estado NOT_FOUND no quede enmascarado por un
                // outputStream todavía abierto de una conexión anterior.
                disconnectBluetooth()

                var filter = IntentFilter(BluetoothDevice.ACTION_FOUND)
                registerReceiver(bluetoothScanBroadcastReceiver, filter)
                filter = IntentFilter(BluetoothAdapter.ACTION_DISCOVERY_STARTED)
                registerReceiver(bluetoothScanBroadcastReceiver, filter)
                filter = IntentFilter(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
                registerReceiver(bluetoothScanBroadcastReceiver, filter)

                bluetoothAdapter!!.startDiscovery()
                progressBar.visibility = View.VISIBLE

            }else{
                requestPermissions()
            }
        }
    }
    private fun init(){
        // Remover el listener anterior que cerraba la actividad
        // toolbar.setNavigationOnClickListener { finish() }
    }

    private fun initBluetooth() {

        val bluetoothManager = applicationContext.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        bluetoothAdapter = bluetoothManager.adapter

        if (bluetoothAdapter != null) {

            if (bluetoothAdapter!!.isEnabled) {
                getPrinter()
                /*if (checkPermission()){

                    var filter = IntentFilter(BluetoothDevice.ACTION_FOUND)
                    registerReceiver(bluetoothScanBroadcastReceiver, filter)
                    filter = IntentFilter(BluetoothAdapter.ACTION_DISCOVERY_STARTED)
                    registerReceiver(bluetoothScanBroadcastReceiver, filter)
                    filter = IntentFilter(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
                    registerReceiver(bluetoothScanBroadcastReceiver, filter)
                    bluetoothAdapter!!.startDiscovery()
                }else{
                    requestPermissions()
                }*/


            } else {
                if (checkPermission()){
                    val intentBluetooth = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
                    resultLauncher.launch(intentBluetooth)
                }else{
                    requestPermissions()
                }

            }
        } else {
            Toast.makeText(applicationContext, "Bluetooth is not available", Toast.LENGTH_LONG).show()
        }
    }

    private var resultLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data: Intent? = result.data
            Toast.makeText(applicationContext, "Permission Bluetooth Granted", Toast.LENGTH_LONG).show()
        }else{
            Toast.makeText(applicationContext, "Permission Bluetooth Denied", Toast.LENGTH_LONG).show()
        }
    }


    private fun checkPermission(): Boolean{

        val permission3 = ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH)
        val permission4 = ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_ADMIN)
        val permission5 = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
        val permission6 = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) { // Snow Cone
            val permission1 = ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN)
            val permission2 = ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT)
//            val permission7 = ContextCompat.checkSelfPermission(this, Manifest.permission.MANAGE_EXTERNAL_STORAGE)
            return permission1 == PackageManager.PERMISSION_GRANTED && permission2 == PackageManager.PERMISSION_GRANTED && permission5 == PackageManager.PERMISSION_GRANTED && permission6 == PackageManager.PERMISSION_GRANTED
        }else if(Build.VERSION.SDK_INT <= Build.VERSION_CODES.R){ // Red Velvet Cake
            return permission3 == PackageManager.PERMISSION_GRANTED && permission4 == PackageManager.PERMISSION_GRANTED && permission5 == PackageManager.PERMISSION_GRANTED && permission6 == PackageManager.PERMISSION_GRANTED
        }else
            return permission3 == PackageManager.PERMISSION_GRANTED && permission5 == PackageManager.PERMISSION_GRANTED && permission6 == PackageManager.PERMISSION_GRANTED
    }

    private fun requestPermissions(){
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) // Snow Cone
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION),200)
        else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P){
            Toast.makeText(applicationContext, "Android 9.0 Pistachio Ice", Toast.LENGTH_LONG).show()
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.BLUETOOTH, Manifest.permission.BLUETOOTH_ADMIN, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION),200)
        }
        else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q){
            Toast.makeText(applicationContext, "Android 10.0 Quince Tart", Toast.LENGTH_LONG).show()
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.BLUETOOTH, Manifest.permission.BLUETOOTH_ADMIN, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION),200)
        }
        else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O){
            Toast.makeText(applicationContext, "Android 8.0 Oreo", Toast.LENGTH_LONG).show()
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.BLUETOOTH, Manifest.permission.BLUETOOTH_ADMIN, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION),200)
        }
        else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N){
            Toast.makeText(applicationContext, "Android 7.0 Nougat", Toast.LENGTH_LONG).show()
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.BLUETOOTH, Manifest.permission.BLUETOOTH_ADMIN, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION),200)
        }
        else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M){
            Toast.makeText(applicationContext, "Android 6.0 Marshmallow", Toast.LENGTH_LONG).show()
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.BLUETOOTH, Manifest.permission.BLUETOOTH_ADMIN, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION),200)
        }
        else {
            val enableBtIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
            requestBluetooth.launch(enableBtIntent)
        }
    }

    private var requestBluetooth = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            //granted
            if(listViewPairedDevices != null)
                getConnectedDevices()
            else
                getPrinter()
            Toast.makeText(applicationContext, "bluetooth request is granted", Toast.LENGTH_LONG).show()
        }else{
            //deny
            Toast.makeText(applicationContext, "bluetooth request is denied", Toast.LENGTH_LONG).show()
        }
    }
    private fun openModal(){
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setCancelable(false)
        dialog.setContentView(R.layout.dialog_show_devices)
        // La ventana no puede ser WRAP_CONTENT: adentro, listViewPairedDevices usa 0dp anclado
        // entre el header y btnClose, y ConstraintLayout no puede resolver ese 0dp si la altura
        // del padre tampoco está definida (termina colapsando la lista a 0 y solo se ve el
        // header pegado al botón CERRAR). Por eso se fija una altura real de la ventana.
        val dialogHeight = (resources.displayMetrics.heightPixels * 0.7).toInt()
        dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, dialogHeight)

        listViewPairedDevices = dialog.findViewById(R.id.listViewPairedDevices)
        textViewNoDevicesFound = dialog.findViewById(R.id.textViewNoDevicesFound)
        listViewPairedDevices.emptyView = textViewNoDevicesFound
        btnClose = dialog.findViewById(R.id.btnClose)
        btnClose.setOnClickListener{
            getPrinter()
            dialog.dismiss()
        }
        getConnectedDevices()
        dialog.show()
    }

    private fun getPrinter(){
        if(preference.getData("printerName") != ""){
            tvPrinterName.text = preference.getData("printerName")
            tvPrinterAddress.text = preference.getData("printerAddress")
            updateConnectionStatus(PrinterConnectionState.CONNECTING)
            initDiscovery()

        }else{
            updateConnectionStatus(PrinterConnectionState.NONE)
        }
    }

    // Refleja en la tarjeta de la impresora (y en btnPrint) el estado real de la conexión.
    // btnPrint solo se habilita cuando el estado es CONNECTED, nunca antes: así se evita que
    // el botón quede activo mientras todavía se está buscando/conectando el dispositivo.
    private fun updateConnectionStatus(state: PrinterConnectionState) {
        val colorRes: Int
        val text: String
        when (state) {
            PrinterConnectionState.NONE -> {
                colorRes = R.color.secondary_text
                text = "Sin impresora seleccionada"
            }
            PrinterConnectionState.CONNECTING -> {
                colorRes = R.color.warning
                text = "Conectando..."
            }
            PrinterConnectionState.CONNECTED -> {
                colorRes = R.color.success
                text = "Conectado"
            }
            PrinterConnectionState.NOT_FOUND -> {
                colorRes = R.color.danger
                text = "No encontrada. Enciéndela y acércate"
            }
            PrinterConnectionState.ERROR -> {
                colorRes = R.color.danger
                text = "Error al conectar"
            }
        }
        val color = ContextCompat.getColor(this, colorRes)
        tvPrinterStatus.text = text
        tvPrinterStatus.setTextColor(color)
        val dotBackground = viewStatusDot.background?.mutate()
        if (dotBackground is GradientDrawable) {
            dotBackground.setColor(color)
            viewStatusDot.background = dotBackground
        }
        btnPrint.isEnabled = state == PrinterConnectionState.CONNECTED
    }

    private fun getConnectedDevices(){

        if(bluetoothAdapter == null) {
            Toast.makeText(applicationContext, "Bluetooth is not available", Toast.LENGTH_LONG).show()
        }else{

            if(bluetoothAdapter!!.isEnabled){

                if (checkPermission()){
                    val pairedDevices = bluetoothAdapter!!.bondedDevices
                    val printerCandidates = pairedDevices.filter { isLikelyPrinter(it) }
                    val savedAddress = preference.getData("printerAddress")
                    // Android no guarda la fecha de emparejamiento, así que no se puede ordenar
                    // por "más reciente". Lo que sí se puede saber es qué dispositivo tiene una
                    // conexión Bluetooth activa en este momento (isConnected() es API oculta,
                    // por eso se invoca por reflexión), y usar eso para distinguir la impresora
                    // realmente en uso de las que quedaron emparejadas de sesiones anteriores.
                    val sortedDevices = printerCandidates.sortedByDescending { isDeviceConnected(it) }
                    val deviceInfoList = sortedDevices.map { device ->
                        BluetoothDeviceInfo(
                            name = device.name ?: "Dispositivo sin nombre",
                            address = device.address,
                            isConnectedNow = isDeviceConnected(device),
                            isSavedPrinter = device.address == savedAddress
                        )
                    }

                    mDevicesAdapter = BluetoothDeviceAdapter(this, deviceInfoList, object : BluetoothDeviceAdapter.OnItemClickListener {
                        override fun onItemClick(device: BluetoothDeviceInfo) {
                            preference.saveData("printerName", device.name)
                            preference.saveData("printerAddress", device.address)
                            updateConnectionStatus(PrinterConnectionState.CONNECTING)
                            btnClose.callOnClick()
                        }
                    })
                    listViewPairedDevices.adapter = mDevicesAdapter
                }else{
                    requestPermissions()
                }

            }
            else{
                Toast.makeText(applicationContext, "bluetoothAdapter is not enabled", Toast.LENGTH_LONG).show()
            }
        }
    }

    // Las impresoras térmicas Bluetooth baratas casi nunca reportan la clase IMAGING/PRINTER
    // correctamente: los módulos seriales SPP genéricos (tipo HC-05) suelen reportarse como
    // COMPUTER, PERIPHERAL o UNCATEGORIZED. Por eso solo se excluyen las categorías que de
    // forma confiable NUNCA son impresoras (requieren perfiles específicos: A2DP/HFP para
    // audio, GATT para wearables, etc.). COMPUTER y NETWORKING se dejaron fuera de la lista
    // porque varias impresoras reales se reportaban con esas clases y quedaban ocultas.
    private fun isLikelyPrinter(device: BluetoothDevice): Boolean {
        val bluetoothClass = device.bluetoothClass ?: return true
        val excludedMajorClasses = setOf(
            BluetoothClass.Device.Major.AUDIO_VIDEO,
            BluetoothClass.Device.Major.PHONE,
            BluetoothClass.Device.Major.WEARABLE,
            BluetoothClass.Device.Major.HEALTH,
            BluetoothClass.Device.Major.TOY
        )
        return bluetoothClass.majorDeviceClass !in excludedMajorClasses
    }

    private fun isDeviceConnected(device: BluetoothDevice): Boolean {
        return try {
            val method = device.javaClass.getMethod("isConnected")
            method.invoke(device) as Boolean
        } catch (e: Exception) {
            false
        }
    }

    private val bluetoothScanBroadcastReceiver = object : BroadcastReceiver() {

        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action){
                BluetoothDevice.ACTION_FOUND -> {
                    // Discovery has found a device. Get the BluetoothDevice
                    // object and its info from the Intent.
                    val device = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                    if (checkPermission()){
                        val deviceName = device!!.name
                        val deviceHardwareAddress = device.address // MAC address
                        Log.d("DISCOVERING-DEVICE", "$deviceName $deviceHardwareAddress")
                        if (!deviceName.isNullOrBlank() && deviceName == preference.getData("printerName")) { // plinter1 Furgon
                            val uuid = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB") //Standard SerialPortService ID

                            bluetoothSocket = device.createRfcommSocketToServiceRecord(uuid)
                            bluetoothAdapter!!.cancelDiscovery()
                            // btnPrint solo se habilita tras un connect() exitoso (dentro de
                            // updateConnectionStatus), nunca antes: antes quedaba habilitado aun
                            // si el connect() fallaba más abajo.
                            try {
                                bluetoothSocket!!.connect()
                                outputStream = bluetoothSocket!!.outputStream
                                updateConnectionStatus(PrinterConnectionState.CONNECTED)
                            } catch (exception: IOException) {
                                updateConnectionStatus(PrinterConnectionState.ERROR)
                                Toast.makeText(applicationContext, "IOException: $exception", Toast.LENGTH_LONG).show()
                            }
                        }
                    }else
                        requestPermissions()
                }
                BluetoothAdapter.ACTION_DISCOVERY_STARTED -> {
                    Log.d("DISCOVERING-STARTED", "isDiscovering")

                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED  -> {
                    Log.d("DISCOVERING-FINISHED", "FinishedDiscovering")
                    progressBar.visibility = View.GONE
                    if (outputStream == null) {
                        updateConnectionStatus(PrinterConnectionState.NOT_FOUND)
                    }
                }
            }


        }
    }


    private fun loadOperation(id: Int) {

        val o = Operation()
        o.operationID=id
        val apiInterface = UserApiService.create(applicationContext).getSaleByID(o)
        apiInterface.enqueue(object : Callback<Operation> {
            override fun onResponse(call: Call<Operation>, response: Response<Operation>) {

                if (response.body() != null) {
                    operation = response.body()!!
                    showOperation()
                    btnDownload.isEnabled = true
                }
            }

            override fun onFailure(call: Call<Operation>, t: Throwable) {
                Log.d("MIKE", "loadOperation. Algo salio mal..." + t.message.toString())
            }
        })
    }

    private fun showOperation(){

        var textTicketPart1 = "DELDIA \n"
        textTicketPart1 += "DISTRIBUCIONES S.A.C. \n"
        textTicketPart1 += "CAL.GENERAL FERNANDINI NRO. 415 URB. SALAVERRY \n"
        textTicketPart1 += "AREQUIPA - AREQUIPA - SOCABAYA \n"
        textTicketPart1 += "RUC 20611894067 \n"
        textTicketPart1 += "TELEFONO 958245315 - 900013520 \n"
        textTicketPart1 += "------------------------------\n"

        textTicketPart1 += operation.documentTypeDisplay + " \n"
        textTicketPart1 += operation.documentNumber + " \n"

        var textTicketPart2 = "CLIENTE: " + operation.clientFullName + " \n"
        textTicketPart2 += operation.clientDocumentType + ": " + operation.clientDocumentNumber +" \n"
        textTicketPart2 += "DIRECCION: " + operation.clientAddress + " \n"
        textTicketPart2 += "CELULAR: " + operation.clientCellphone + " \n"
        textTicketPart2 += "FECHA: " + operation.operationDate + " \n"
        textTicketPart2 += "HORA: " + operation.operationTime + " \n"
        textTicketPart2 += "VENDEDOR: " + operation.userFullName.take(15) + " \n"
        textTicketPart2 += "CUADRILLA: ${operation.gangName} ${operation.clientVisitDayDisplay.take(2)}-${operation.clientObservation} \n"
        textTicketPart2 += "TIPO ENTREGA: ${operation.physicalDistributionDisplay} \n"

        val textTicketPart3 = "------------------------------\n"
        var textTicketPart4 = ""

        for (item in operation.details){
            textTicketPart4 += item.productSaleName.trim() + " \n"
            textTicketPart4 += "${item.quantity}  x  ${dfZero.format(item.price)}  =  ${dfZero.format(item.subtotal)} \n"
        }

        val textTicketPart5 = "------------------------------\n"
        var textTicketPart6 = ""
        val base: Double = Math.round(operation.total / (1.18) * 100.0) / 100.0
        val igv: Double = Math.round((operation.total - base) * 100.0) / 100.0
        textTicketPart6 += "OP. GRAVADAS: S/ ${dfZero.format(base)} \n"
        textTicketPart6 += "IGV: S/ ${dfZero.format(igv)} \n"
        textTicketPart6 += "OP. GRATUITAS: S/ ${dfZero.format(operation.totalFree)} \n\n"
        textTicketPart6 += "TOTAL A PAGAR: S/ ${dfZero.format(operation.total)} \n\n\n"

        val textTicketPart7 = "SON: ${operation.numberToCurrency} \n\n"

        var textTicketPart8 = "Representacion impresa de la \n"
        textTicketPart8 += "${operation.documentTypeDisplay} DE VENTA ELECTRONICA,\n"
        textTicketPart8 += "consulte el documento en \n"
        textTicketPart8 += "https://www.tuf4ct.com/cpe\n"
        textTicketPart8 += "GRACIAS POR SU COMPRA! \n"


        textViewOperationPart1.text = textTicketPart1
        textViewOperationPart2.text = textTicketPart2

        textViewOperationPart3.text = textTicketPart3
        textViewOperationPart4.text = textTicketPart4
        textViewOperationPart5.text = textTicketPart5
        textViewOperationPart6.text = textTicketPart6

        textViewOperationPart7.text = textTicketPart7
        textViewOperationPart8.text = textTicketPart8
    }

    private fun downloadTicket(){
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
        {
            if (!Environment.isExternalStorageManager())
            {

                val tk = Ticket(applicationContext!!, operation)
                tk.generatePDF()


                Handler().postDelayed({
//                    Log.d("MIKE", "Se genero el pdf. ${tk.getFilePathDirectory()}")
                    val internal = File("/sdcard/Documents/4SOFT-PDF")
//                    val internalContents: Array<File> = internal.listFiles()!!
//                    for (i in internalContents) {
//                        Log.d("MIKE", "directorio name:${i.name} path: ${i.path}")
//                    }

//                    val specificFile = File("/sdcard/Documents/4SOFT-PDF", "${operation.documentNumber}.pdf")
//                    Log.d("MIKE", "directorio specificFile: ${specificFile.name}")

                    val shareIntent = Intent(Intent.ACTION_SEND)
//                shareIntent.putExtra(Intent.EXTRA_STREAM,  uriFromFile(applicationContext,File(this.getExternalFilesDir(null)?.absolutePath.toString(), "$aName")))
                    shareIntent.putExtra(Intent.EXTRA_STREAM,  uriFromFile(applicationContext,File(internal.absolutePath.toString(), "${operation.documentNumber}.pdf")))
                    shareIntent.flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
                    shareIntent.type = "application/pdf"
//                    startActivity(Intent.createChooser(shareIntent, "share.."))


                    val chooser = Intent.createChooser(shareIntent, "Share File")

                    val resInfoList = this.packageManager.queryIntentActivities(
                        chooser,
                        PackageManager.MATCH_DEFAULT_ONLY
                    )

                    for (resolveInfo in resInfoList) {
                        val packageName = resolveInfo.activityInfo.packageName
                        grantUriPermission(
                            packageName,
                            uriFromFile(applicationContext,File(internal.absolutePath.toString(), "${operation.documentNumber}.pdf")),
                            Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                    startActivity(chooser)


                }, 1000)
            }
            else{

                Toast.makeText(applicationContext, "Permission needed!", Toast.LENGTH_SHORT).show()

            }

        }


            // Delay of 5 sec
//            Timer().schedule(2000){
//
//                Toast.makeText(applicationContext, "Se genero el pdf. ${tk.getFilePathDirectory()}", Toast.LENGTH_SHORT).show()
//                val shareIntent = Intent()
//                shareIntent.action = Intent.ACTION_SEND
//                shareIntent.type = "application/pdf"
//                shareIntent.addCategory(Intent.CATEGORY_OPENABLE)
////        startActivityForResult(shareIntent, 12)
////        shareIntent.putExtra(Intent.EXTRA_STREAM, tk.getFilePathDirectory())
//                ContextCompat.startActivity(applicationContext, Intent.createChooser(shareIntent, "Compartiendo archivo"), null)
//            }

    }

    private fun uriFromFile(context:Context, file:File):Uri {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N)
        {
            return FileProvider.getUriForFile(context, BuildConfig.APPLICATION_ID + ".provider", file)
        }
        else
        {
            return Uri.fromFile(file)
        }
    }

    private fun printTicket(){
        if (outputStream != null) {

            val format = byteArrayOf(27, 33, 0)
            val arrayOfByte1 = byteArrayOf(27, 33, 0)
            format[2] = (0x8 or arrayOfByte1[2].toInt()).toByte()  // Bold
//                format[2] = (0x10 or arrayOfByte1[2].toInt()).toByte()  // Height
//                format[2] = (0x1 or arrayOfByte1[1].toInt()).toByte()  // Small

            outputStream!!.write(PrinterCommands.INIT)
            outputStream!!.write(PrinterCommands.ESC_ALIGN_CENTER)
//                outputStream!!.write(format)
            outputStream!!.write(format)
            outputStream!!.write("DELDIA \n".toByteArray())
            format[2] = (0x0 or arrayOfByte1[2].toInt()).toByte()
            outputStream!!.write(PrinterCommands.ESC_CANCEL_BOLD)
            outputStream!!.write("DISTRIBUCIONES S.A.C. \n".toByteArray())
            outputStream!!.write("CAL.GENERAL FERNANDINI NRO. 415 URB. SALAVERRY \n".toByteArray(Charsets.UTF_8))
            outputStream!!.write("AREQUIPA - AREQUIPA - SOCABAYA \n".toByteArray())
            outputStream!!.write("RUC 20611894067 \n".toByteArray())
            outputStream!!.write("TELEFONO 958245315 - 900013520 \n".toByteArray())
            outputStream!!.write("------------------------------\n".toByteArray())

            outputStream!!.write(String("${operation.documentTypeDisplay} \n".toByteArray(Charsets.UTF_8), StandardCharsets.UTF_8).toByteArray())
            outputStream!!.write("${operation.documentNumber} \n".toByteArray())

            outputStream!!.write(PrinterCommands.ESC_ALIGN_LEFT)
            outputStream!!.write("\n".toByteArray())
            format[2] = (0x8 or arrayOfByte1[2].toInt()).toByte()
            outputStream!!.write(format)
            outputStream!!.write("CLIENTE: ${operation.clientFullName} \n".toByteArray())
            format[2] = (0x0 or arrayOfByte1[2].toInt()).toByte()
            outputStream!!.write(PrinterCommands.ESC_CANCEL_BOLD)
            outputStream!!.write("${operation.clientDocumentType}: ${operation.clientDocumentNumber} \n".toByteArray())
            outputStream!!.write("DIRECCION: ${operation.clientAddress} \n".toByteArray())
            outputStream!!.write("CELULAR: ${operation.clientCellphone} \n".toByteArray())
            outputStream!!.write("FECHA: ${operation.operationDate} \n".toByteArray())
            outputStream!!.write("HORA: ${operation.operationTime} \n".toByteArray())
            outputStream!!.write("VENDEDOR: ${operation.userFullName.take(15)} \n".toByteArray())
            outputStream!!.write("CUADRILLA: ${operation.gangName} ${operation.clientVisitDayDisplay.take(2)}-${operation.clientObservation} \n".toByteArray())
            outputStream!!.write("TIPO ENTREGA: ${operation.physicalDistributionDisplay} \n".toByteArray())
            outputStream!!.write(PrinterCommands.ESC_ALIGN_CENTER)
            outputStream!!.write("------------------------------\n".toByteArray())

            for (item in operation.details){
                outputStream!!.write(PrinterCommands.ESC_ALIGN_LEFT)
                outputStream!!.write("${item.productSaleName.trim()} \n".toByteArray())
                outputStream!!.write(PrinterCommands.ESC_ALIGN_RIGHT)
                outputStream!!.write("${item.quantity}  x  ${dfZero.format(item.price)}  =  ${dfZero.format(item.subtotal)} \n".toByteArray())
            }

            outputStream!!.write(PrinterCommands.ESC_ALIGN_CENTER)
            outputStream!!.write("------------------------------\n".toByteArray())


            val base: Double = Math.round(operation.total / (1.18) * 100.0) / 100.0
            val igv: Double = Math.round((operation.total - base) * 100.0) / 100.0


            outputStream!!.write(format)
            outputStream!!.write(PrinterCommands.ESC_ALIGN_RIGHT)
            outputStream!!.write("OP. GRAVADAS: S/ ${dfZero.format(base)} \n".toByteArray())
            outputStream!!.write("IGV: S/ ${dfZero.format(igv)} \n".toByteArray())
            outputStream!!.write("OP. GRATUITAS: S/ ${dfZero.format(operation.totalFree)} \n".toByteArray())
            outputStream!!.write("\n".toByteArray())
            outputStream!!.write("\n".toByteArray())
            format[2] = (0x8 or arrayOfByte1[2].toInt()).toByte()
            outputStream!!.write(format)
            outputStream!!.write("TOTAL A PAGAR: S/ ${dfZero.format(operation.total)} \n".toByteArray())
            format[2] = (0x0 or arrayOfByte1[2].toInt()).toByte()

            outputStream!!.write("\n".toByteArray())
            outputStream!!.write("\n".toByteArray())
            outputStream!!.write(PrinterCommands.ESC_ALIGN_LEFT)
            outputStream!!.write("SON: ${operation.numberToCurrency} \n".toByteArray())
            outputStream!!.write("\n".toByteArray())

            outputStream!!.write(PrinterCommands.ESC_ALIGN_CENTER)
//                format[2] = (0x1 or arrayOfByte1[1].toInt()).toByte()
//                outputStream!!.write(format)
            outputStream!!.write("Representacion impresa de la \n".toByteArray())
            outputStream!!.write("${operation.documentTypeDisplay} DE VENTA ELECTRONICA,\n".toByteArray())
            outputStream!!.write("consulte el documento en \n".toByteArray())
            outputStream!!.write("https://www.tuf4ct.com/cpe\n".toByteArray())
            outputStream!!.write("GRACIAS POR SU COMPRA! \n".toByteArray())
            outputStream!!.write("\n".toByteArray())
            outputStream!!.write("\n".toByteArray())

            // outputStream!!.write("TOC 20220906-00000-542216 \n".toByteArray())

            outputStream!!.write(PrinterCommands.FEED_LINE)

            // disconnectBluetooth()

            // val i = Intent(this@PrintActivity, MainActivity::class.java)
            /*val bundle = Bundle().apply {
                putInt("userID", operation.userID)
                putInt("operationID", operation.operationID.toInt())
            }*/

            // startActivity(i)

        }
        else{
//            if (checkPermission()){
//                bluetoothAdapter!!.startDiscovery()
//                val filter = IntentFilter(BluetoothDevice.ACTION_FOUND)
//                registerReceiver(bluetoothScanBroadcastReceiver, filter)
//            }else{
//                requestPermissions()
//            }
             Toast.makeText(applicationContext, "No hay flujo de salida de bytes", Toast.LENGTH_LONG).show()
        }
    }
    private fun disconnectBluetooth(){
        // La variable local shadowing de outputStream (siempre null) impedía que esta función
        // cerrara o limpiara la conexión real; por eso una reconexión a otra impresora podía
        // quedarse "CONECTADA" en la UI usando el outputStream viejo de la impresora anterior.
        try {
            outputStream?.close()
        } catch (e: IOException ){}

        try {
            bluetoothSocket?.close()
        } catch (e: IOException){}

        outputStream = null
        bluetoothSocket = null
    }

    override fun onResume() {
        super.onResume()
        val filter = IntentFilter(BluetoothDevice.ACTION_FOUND)
        registerReceiver(bluetoothScanBroadcastReceiver, filter)
    }

    override fun onPause() {
        super.onPause()
        unregisterReceiver(bluetoothScanBroadcastReceiver)
    }

    /*override fun onDestroy() {
        super.onDestroy()
        if (bluetoothAdapter != null)
            bluetoothAdapter!!.cancelDiscovery()
    }*/
    
}