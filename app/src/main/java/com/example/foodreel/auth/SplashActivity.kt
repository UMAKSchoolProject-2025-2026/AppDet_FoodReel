package com.example.foodreel.auth

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.foodreel.App
import com.example.foodreel.R
import com.example.foodreel.feed.FeedActivity
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.filter.PostgrestFilterBuilder
import kotlinx.serialization.Serializable

class SplashActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)
        // show the splash screen while we check the session

        checkSession()
    }

    private fun checkSession() {
        CoroutineScope(Dispatchers.IO).launch {
            // run the session check on a background thread
            // because retrieving the session may involve a network call

            try {
                val session = App.supabase.auth.currentSessionOrNull()
                // currentSessionOrNull() checks if Supabase has a stored
                // valid session token from a previous login
                // returns null if no session exists or it has expired

                if (session != null) {
                    // session exists — fetch the user's data and
                    // restore them into SessionManager so the rest
                    // of the app can access their info

                    val userId = session.user?.id ?: throw Exception("No user in session")
                    val email = session.user?.email ?: ""

                    val response = App.supabase.postgrest["users"]
                        .select() {
                            filter {
                                eq("id", userId)
                            }
                        }
                        .decodeSingle<Map<String, String>>()

                    val user = User(
                        id = userId,
                        email = email,
                        username = response["username"] ?: ""
                    )
                    SessionManager.setUser(user)
                    // restore the user into SessionManager so every
                    // other class can access it via SessionManager.currentUser

                    withContext(Dispatchers.Main) {
                        goToFeed()
                    }

                } else {
                    // no session — send them to login
                    withContext(Dispatchers.Main) {
                        goToLogin()
                    }
                }

            } catch (e: Exception) {
                // if anything goes wrong just send them to login
                // better to make them log in again than to crash
                withContext(Dispatchers.Main) {
                    goToLogin()
                }
            }
        }
    }

    private fun goToFeed() {
        val intent = Intent(this, FeedActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        // clears the back stack so they can't press back to the splash screen
        startActivity(intent)
        finish()
    }

    private fun goToLogin() {
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
}