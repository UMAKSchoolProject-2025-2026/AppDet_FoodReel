package com.example.foodreel

import android.app.Application
import android.util.Log
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage
class App : Application()   {

    companion object {
        lateinit var supabase: io.github.jan.supabase.SupabaseClient
    }

    override fun onCreate() {
        super.onCreate()
        supabase = createSupabaseClient(
            supabaseUrl = "https://zooeufstrgmjhhbgovtr.supabase.co",
            supabaseKey = "sb_publishable_DlZFp_FYIkaJ4FJ8ZpVCXA_pS4EAiaM"
        ) {
            install(Auth)
            install(Postgrest)
            install(Storage)
        }

        Log.d("Supabase", "Supabase initialized")
    }
}