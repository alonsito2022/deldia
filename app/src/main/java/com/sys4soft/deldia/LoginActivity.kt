package com.sys4soft.deldia

import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import com.sys4soft.deldia.localdatabase.Preference
import com.sys4soft.deldia.models.ResponseApi
import com.sys4soft.deldia.models.ResponseLogin
import com.sys4soft.deldia.models.User
import com.sys4soft.deldia.retrofit.UserApiService
import com.sys4soft.deldia.utils.AppUpdateChecker
import com.sys4soft.deldia.databinding.ActivityLoginBinding
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.text.SimpleDateFormat
import java.util.*
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.sys4soft.deldia.models.Schedule

class LoginActivity : AppCompatActivity(), View.OnClickListener {
    lateinit var preference: Preference

    private lateinit var binding: ActivityLoginBinding
    private val updateChecker = AppUpdateChecker(this)

    companion object {
        const val PREF_TOKEN = "TOKEN"
        const val PREF_USER_ID = "userID"
        const val PREF_USER_NAME = "userName"
        const val PREF_USER_LAST_NAME = "userLastName"
        const val PREF_USER_DOCUMENT = "userDocument"
        const val PREF_USER_EMAIL = "userEmail"
        const val PREF_SUBSIDIARY_ID = "subsidiaryID"
        const val PREF_SUBSIDIARY_NAME = "subsidiaryName"
        const val PREF_VEHICLE_ID = "vehicleID"
        const val PREF_VEHICLE_LICENSE_PLATE = "vehicleLicensePlate"
        const val PREF_QUOTATION_WAREHOUSE_ID = "quotationWarehouseID"
        const val PREF_QUOTATION_WAREHOUSE_NAME = "quotationWarehouseName"
        const val PREF_GANG_ID = "gangID"
        const val PREF_GANG_NAME = "gangName"
        const val PREF_TOKEN_DATE = "token"
        const val PREF_IS_STAFF = "isStaff"
        const val PREF_USER_ADDRESS = "userAddress"
        const val PREF_USER_ROLE_NAME = "userRoleName"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root) // This is the only setContentView you need
        supportActionBar?.hide()
        binding.btnLogin.setOnClickListener(this)
        binding.textViewVersion.text = getString(R.string.app_version, BuildConfig.VERSION_NAME)

        preference = Preference(applicationContext)

        if(preference.getData("TOKEN") != ""){
            startActivity(Intent(applicationContext, MainActivity::class.java))
            finish()
        }
    }

    override fun onResume() {
        super.onResume()
        updateChecker.check()
    }

    override fun onDestroy() {
        updateChecker.dismiss()
        super.onDestroy()
    }

    override fun onClick(p0: View?) {
        when (p0) {
            binding.btnLogin -> login()
        }
    }

    private fun login(){
        val email =  binding.emailLogin.text.toString().trim()
        val password =  binding.passwordLogin.text.toString().trim()
        if(email.isEmpty() || password.isEmpty()){
            showToast("Todos los campos son requeridos")
        }else{

            val user = User()
            user.email = email
            user.password = password
            restAuth(user)
        }
    }

    private  fun restAuth(u: User){
        val apiInterface=UserApiService.create(applicationContext).getAuth(u)
        apiInterface.enqueue(object : Callback<ResponseApi> {
            override fun onResponse(call: Call<ResponseApi>, response: Response<ResponseApi>) {
                if (response.isSuccessful) {
                    response.body()?.let { r ->
                        // Verificar si hay un mensaje de error en la respuesta
                        if (r.detail.isNotEmpty()) {
                            showToast(r.detail)
                        } else if (r.access.isNotEmpty()) {
                            preference.saveData("TOKEN", r.access)
                            getUser(r.access)
                        } else {
                            showToast("Acceso no autorizado o credenciales incorrectas.")
                        }
                    } ?: run {
                        showToast("Acceso no autorizado o credenciales incorrectas.")
                    }
                } else {
                    // Manejar errores HTTP (400, 401, 403, etc.)
                    try {
                        val errorBody = response.errorBody()?.string()
                        if (errorBody != null) {
                            // Intentar parsear el JSON de error
                            val gson = com.google.gson.Gson()
                            val errorResponse = gson.fromJson(errorBody, ResponseApi::class.java)
                            if (errorResponse.detail.isNotEmpty()) {
                                showToast(errorResponse.detail)
                            } else {
                                showToast("Error de autenticación: ${response.code()}")
                            }
                        } else {
                            showToast("Error de autenticación: ${response.code()}")
                        }
                    } catch (e: Exception) {
                        showToast("Error de autenticación: ${response.code()}")
                    }
                }
            }

            override fun onFailure(call: Call<ResponseApi>, t: Throwable) {
                Toast.makeText(this@LoginActivity, t.message.toString(), Toast.LENGTH_SHORT).show()
            }
        })
    }
    private fun getUser(t:String){
        var apiInterface= UserApiService.create(applicationContext).getLogin(token="Bearer $t")
        apiInterface.enqueue(object : Callback<ResponseLogin> {
            override fun onResponse(call: Call<ResponseLogin>, response: Response<ResponseLogin>) {
                response.body()?.let { r ->
                    preference.apply {
                        saveData(PREF_USER_ID, r.user_id.toString())
                        saveData(PREF_USER_NAME, r.first_name)
                        saveData(PREF_USER_LAST_NAME, r.last_name)
                        saveData(PREF_USER_DOCUMENT, r.document)
                        saveData(PREF_USER_EMAIL, r.email)
                        saveData(PREF_USER_ADDRESS, r.address)
                        saveData(PREF_USER_ROLE_NAME, r.roleName)
                        saveData(PREF_SUBSIDIARY_ID, r.subsidiary.subsidiary_id.toString())
                        saveData(PREF_SUBSIDIARY_NAME, r.subsidiary.name)
                        saveData(PREF_VEHICLE_ID, r.vehicle.vehicleID.toString())
                        saveData(PREF_VEHICLE_LICENSE_PLATE, r.vehicle.vehicleLicensePlate)
                        saveData(PREF_QUOTATION_WAREHOUSE_ID, r.vehicle.quotationWarehouseID.toString())
                        saveData(PREF_QUOTATION_WAREHOUSE_NAME, r.vehicle.quotationWarehouseName)
                        saveData(PREF_GANG_ID, r.vehicle.gangID.toString())
                        saveData(PREF_GANG_NAME, r.vehicle.gangName.toString())
                        saveData(PREF_TOKEN_DATE, SimpleDateFormat("yyyy-MM-dd").format(Date()).toString())
                        saveData(PREF_IS_STAFF, if (r.is_staff) "true" else "false")
                    }
                    
                    // Validar horario antes de proceder
                    validateScheduleAndEnter(r.roleName, r.is_staff)
                } ?: run {
                    showToast("Error al obtener los datos del usuario.")
                }
            }

            override fun onFailure(call: Call<ResponseLogin>, t: Throwable) {
                Toast.makeText(this@LoginActivity, t.message.toString(), Toast.LENGTH_SHORT).show()
                Log.d("APP", t.message.toString())
            }
        })
    }

    private fun validateScheduleAndEnter(roleName: String, isStaff: Boolean) {
        if (isStaff) {
            startMainActivity()
            return
        }

        val apiInterface = UserApiService.create(applicationContext).getSchedules()
        apiInterface.enqueue(object : Callback<ArrayList<Schedule>> {
            override fun onResponse(call: Call<ArrayList<Schedule>>, response: Response<ArrayList<Schedule>>) {
                if (response.isSuccessful && response.body() != null) {
                    val schedules = response.body()!!
                    val gson = Gson()
                    preference.saveData("SCHEDULES", gson.toJson(schedules))

                    val schedule = schedules.find { it.roleName.equals(roleName, ignoreCase = true) }

                    if (schedule == null || !schedule.hasRestrictions) {
                        startMainActivity()
                        return
                    }

                    val now = Calendar.getInstance()
                    val currentDayRaw = SimpleDateFormat("EEEE", Locale("es", "ES")).format(now.time).toUpperCase(Locale.ROOT)
                    val currentDay = currentDayRaw.replace("Á", "A")
                        .replace("É", "E")
                        .replace("Í", "I")
                        .replace("Ó", "O")
                        .replace("Ú", "U")
                    val currentTime = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(now.time)

                    // Validar día
                    val allowedDays = schedule.daysOfWeek.split("-")
                    val isAllowedDay = allowedDays.any { it.equals(currentDay, ignoreCase = true) }

                    if (!isAllowedDay) {
                        showToast("Acceso denegado: Hoy ($currentDayRaw) no laboras.")
                        preference.clearPreference()
                        return
                    }

                    // Validar hora
                    if (currentTime < schedule.startTime || currentTime > schedule.endTime) {
                        showToast("Acceso denegado: Tu horario es de ${schedule.startTime} a ${schedule.endTime}")
                        preference.clearPreference()
                        return
                    }

                    startMainActivity()
                } else {
                    // En caso de error de red con los horarios, permitimos el acceso para no bloquear al usuario
                    startMainActivity()
                }
            }

            override fun onFailure(call: Call<ArrayList<Schedule>>, t: Throwable) {
                startMainActivity()
            }
        })
    }

    private fun startMainActivity() {
        startActivity(Intent(applicationContext, MainActivity::class.java))
        finish()
    }

    private fun showToast(text:String){
        Toast.makeText(this@LoginActivity, text, Toast.LENGTH_SHORT).show()
    }
}