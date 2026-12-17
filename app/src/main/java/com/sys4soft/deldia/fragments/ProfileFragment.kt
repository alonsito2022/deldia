package com.sys4soft.deldia.fragments

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import com.sys4soft.deldia.BluetoothActivity
import com.sys4soft.deldia.BuildConfig
import com.sys4soft.deldia.LoginActivity
import com.sys4soft.deldia.R
import com.sys4soft.deldia.localdatabase.Preference
import com.sys4soft.deldia.models.ResponseLogin
import com.sys4soft.deldia.retrofit.UserApiService
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.text.SimpleDateFormat
import java.util.Date

class ProfileFragment : Fragment() {
    private var globalContext: Context? = null
    lateinit var preference: Preference

    private lateinit var btnSettingBluetooth: Button
    private lateinit var btnRefreshProfile: Button
    private lateinit var editTextGangName: EditText
    private lateinit var editTextVehicle: EditText
    private lateinit var editTextUserRoleName: EditText
    private lateinit var editTextWarehouseSale: EditText
    private lateinit var editTextWarehouseQuotation: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        globalContext = this.activity
        preference = Preference(globalContext)


    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // Inflate the layout for this fragment
        return inflater.inflate(R.layout.fragment_profile, container, false)
    }


    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val editTextUserName = view.findViewById<EditText>(R.id.editTextUserName)
        val editTextUserEmail = view.findViewById<EditText>(R.id.editTextUserEmail)
        val editTextUserAddress = view.findViewById<EditText>(R.id.editTextUserAddress)
        editTextGangName = view.findViewById(R.id.editTextGangName)
        editTextVehicle = view.findViewById(R.id.editTextVehicle)
        editTextUserRoleName = view.findViewById(R.id.editTextUserRoleName)
        editTextWarehouseSale = view.findViewById(R.id.editTextWarehouseSale)
        editTextWarehouseQuotation = view.findViewById(R.id.editTextWarehouseQuotation)

        val fullName = preference.getData("userName") + " " + preference.getData("userLastName")
        editTextUserName.setText(fullName)
        editTextUserEmail.setText(preference.getData("userEmail"))
        editTextUserAddress.setText(preference.getData("userAddress"))
        view.findViewById<TextView>(R.id.textViewVersion).text =
            getString(R.string.app_version, BuildConfig.VERSION_NAME)
        showStoredProfileData()

        btnSettingBluetooth = view.findViewById(R.id.btnSettingBluetooth)
        btnSettingBluetooth.setOnClickListener {
            val intent = Intent(globalContext as Activity, BluetoothActivity::class.java)
            startActivity(intent)
        }

        btnRefreshProfile = view.findViewById(R.id.btnRefreshProfile)
        btnRefreshProfile.setOnClickListener {
            refreshProfileData()
        }

    }

    // Los almacenes dependen del rol (cuadrilla/ruta para repartidores, central para
    // preventistas), así que se muestran los que ya guardó el login y se pueden
    // refrescar sin tener que cerrar sesión.
    private fun showStoredProfileData() {
        editTextGangName.setText(preference.getData("gangName"))
        editTextVehicle.setText(preference.getData("vehicleLicensePlate"))
        editTextUserRoleName.setText(preference.getData("userRoleName"))
        editTextWarehouseSale.setText(preference.getData("vehicleLicensePlate"))
        editTextWarehouseQuotation.setText(preference.getData("quotationWarehouseName"))
    }

    private fun refreshProfileData() {
        val token = preference.getData("TOKEN")
        if (token.isEmpty()) {
            Toast.makeText(globalContext, "No hay sesión activa", Toast.LENGTH_SHORT).show()
            return
        }
        val apiInterface = UserApiService.create(globalContext!!).getLogin(token = "Bearer $token")
        apiInterface.enqueue(object : Callback<ResponseLogin> {
            override fun onResponse(call: Call<ResponseLogin>, response: Response<ResponseLogin>) {
                response.body()?.let { r ->
                    preference.apply {
                        saveData(LoginActivity.PREF_USER_ROLE_NAME, r.roleName)
                        saveData(LoginActivity.PREF_VEHICLE_ID, r.vehicle.vehicleID.toString())
                        saveData(LoginActivity.PREF_VEHICLE_LICENSE_PLATE, r.vehicle.vehicleLicensePlate)
                        saveData(LoginActivity.PREF_QUOTATION_WAREHOUSE_ID, r.vehicle.quotationWarehouseID.toString())
                        saveData(LoginActivity.PREF_QUOTATION_WAREHOUSE_NAME, r.vehicle.quotationWarehouseName)
                        saveData(LoginActivity.PREF_GANG_ID, r.vehicle.gangID.toString())
                        saveData(LoginActivity.PREF_GANG_NAME, r.vehicle.gangName)
                        saveData(LoginActivity.PREF_TOKEN_DATE, SimpleDateFormat("yyyy-MM-dd").format(Date()).toString())
                    }
                    showStoredProfileData()
                    Toast.makeText(globalContext, "Datos actualizados", Toast.LENGTH_SHORT).show()
                } ?: run {
                    Toast.makeText(globalContext, "No se pudo actualizar la información", Toast.LENGTH_SHORT).show()
                }
            }

            override fun onFailure(call: Call<ResponseLogin>, t: Throwable) {
                Toast.makeText(globalContext, "Error al actualizar: ${t.message}", Toast.LENGTH_SHORT).show()
            }
        })
    }

}