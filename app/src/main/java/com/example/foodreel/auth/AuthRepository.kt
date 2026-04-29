package com.example.foodreel.auth

import android.util.Log
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.foodreel.App

class AuthRepository {
    //The class that talks to supabase

    private val supabase = App.supabase
    // pulls the single Supabase client we set up in App.kt
    // we don't create a new one, we reuse the same one everywhere

    private val scope = CoroutineScope(Dispatchers.IO)
    // Supabase calls are network requests so they can't run on the
    // main thread — Android will crash the app if you try
    // Dispatchers.IO is a background thread pool made for network/db work
    // CoroutineScope lets us launch background tasks from this class

    fun signUp(email: String, password: String, username: String, onResult: (Boolean, String?) -> Unit) {
        scope.launch {
            try {
                // Step 1 — create the auth user
                supabase.auth.signUpWith(Email) {
                    this.email = email
                    this.password = password
                }
                // with email confirmation OFF, Supabase automatically
                // signs the user in after sign up so we can retrieve
                // the session immediately after this call

                // Step 2 — retrieve the session that was just created
                val session = supabase.auth.currentSessionOrNull()
                    ?: throw Exception("Sign up succeeded but no session was created. Check if email confirmation is disabled in Supabase.")
                // if this still throws after turning off confirmation,
                // the session truly wasn't created and something else is wrong

                val userId = session.user?.id
                    ?: throw Exception("Session exists but user ID is missing")

                // Step 3 — insert username into your public users table
                supabase.postgrest["users"].insert(
                    mapOf(
                        "id" to userId,
                        "email" to email,
                        "username" to username
                    )
                )

                // Step 4 — store in SessionManager
                val user = User(id = userId, email = email, username = username)
                SessionManager.setUser(user)

                Log.d("AuthRepository", "Sign up success: $email")

                withContext(Dispatchers.Main) {
                    onResult(true, null)
                }

            } catch (e: Exception) {
                Log.e("AuthRepository", "Sign up failed: ${e.message}")
                withContext(Dispatchers.Main) {
                    onResult(false, e.message)
                }
            }
        }
    }

    fun signIn(email: String, password: String, onResult: (Boolean, String?) -> Unit) {
        scope.launch {
            try {

                // Step 1 — attempt sign in with Supabase Auth
                supabase.auth.signInWith(Email) {
                    this.email = email
                    this.password = password
                    // Supabase checks the credentials against auth.users
                    // if wrong it throws an exception which we catch below
                }

                // Step 2 — get the logged in user's ID
                val userId = supabase.auth.currentUserOrNull()?.id
                    ?: throw Exception("User ID not found after sign in")

                // Step 3 — fetch the username from your public users table
                // Supabase Auth doesn't store username so we get it ourselves
                val response = supabase.postgrest["users"]
                    .select() {
                        filter {
                            eq("id", userId)
                            // eq means "where id equals userId"
                        }
                    }
                    .decodeSingle<Map<String, String>>()
                // decodeSingle reads exactly one row back as a Map
                // so response["username"] gives us the username string

                // Step 4 — build the User object and store it
                val user = User(
                    id = userId,
                    email = email,
                    username = response["username"] ?: ""
                )
                SessionManager.setUser(user)

                Log.d("AuthRepository", "Sign in success: $email")

                withContext(Dispatchers.Main) {
                    onResult(true, null)
                }

            }catch (e: Exception) {
                Log.e("AuthRepository", "Sign in failed: ${e.message}")

                withContext(Dispatchers.Main) {
                    onResult(false, e.message)
                }
            }
        }
    }

    fun signOut(onResult: (Boolean) -> Unit) {
        scope.launch {
            try {
                supabase.auth.signOut()
                // tells Supabase to invalidate the session token

                SessionManager.clear()
                // wipes the local user so the app treats them as logged out

                Log.d("AuthRepository", "Sign out success")

                withContext(Dispatchers.Main) {
                    onResult(true)
                }

            } catch (e: Exception) {
                Log.e("AuthRepository", "Sign out failed: ${e.message}")

                withContext(Dispatchers.Main) {
                    onResult(false)
                }
            }
        }
    }
}