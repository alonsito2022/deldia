package com.sys4soft.deldia.localdatabase

import android.content.Context
import android.content.SharedPreferences

class Preference {
    private val PREFERENCE_NAME = "MY_PREFERENCE"
    lateinit var context: Context
    lateinit var preferences: SharedPreferences

    constructor(context: Context?){
        this.context = context!!
        preferences = context.getSharedPreferences("MY_PREFERENCE", Context.MODE_PRIVATE)
    }

    public fun saveData(key:String, value: String){
        // apply() es asíncrono (solo el flush a disco, el mapa en memoria se actualiza al instante,
        // por lo que un getData() inmediato después sigue viendo el valor nuevo). commit() es
        // bloqueante y, llamado en cada tecla presionada (ej. backup de preventa en cada dígito),
        // congelaba el hilo principal el tiempo suficiente para que el sistema cierre el teclado.
        var editor = preferences.edit()
        editor.putString(key, value)
        editor.apply()
    }

    public fun getData(key:String): String{
        return preferences.getString(key, "")!!
    }

    public fun clearPreference(){
        var editor = preferences.edit()
        editor.clear()
        editor.commit()
    }
}