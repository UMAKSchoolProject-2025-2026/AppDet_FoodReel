package com.example.foodreel.auth

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.foodreel.R
import com.example.foodreel.feed.FeedActivity

class SignUpActivity : AppCompatActivity() {

    private lateinit var etUsername: EditText
    private lateinit var etEmail: EditText
    private lateinit var etPassword: EditText
    private lateinit var btnSignUp: Button
    private lateinit var tvGoToLogin: TextView

    private val authRepository by lazy { AuthRepository() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_signup)

        etUsername = findViewById(R.id.etUsername)
        etEmail = findViewById(R.id.etEmail)
        etPassword = findViewById(R.id.etPassword)
        btnSignUp = findViewById(R.id.btnSignUp)
        tvGoToLogin = findViewById(R.id.tvGoToLogin)

        btnSignUp.setOnClickListener {
            handleSignUp()
        }

        tvGoToLogin.setOnClickListener {
            // go back to LoginActivity
            // finish() closes SignUpActivity instead of stacking
            // a new LoginActivity on top of it
            finish()
        }
    }

    private fun handleSignUp() {
        val username = etUsername.text.toString().trim()
        val email = etEmail.text.toString().trim()
        val password = etPassword.text.toString().trim()

        if (username.isEmpty() || email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Please fill in all fields", Toast.LENGTH_SHORT).show()
            return
        }

        if (password.length < 6) {
            Toast.makeText(this, "Password must be at least 6 characters", Toast.LENGTH_SHORT).show()
            // Supabase enforces minimum 6 characters anyway but checking
            // early here avoids a round trip to the server for a known failure
            return
        }

        btnSignUp.isEnabled = false

        authRepository.signUp(email, password, username) { success, errorMessage ->
            if (success) {
                Toast.makeText(this, "Account created!", Toast.LENGTH_SHORT).show()

                val intent = Intent(this, FeedActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
                finish()

            } else {
                Toast.makeText(this, errorMessage ?: "Sign up failed", Toast.LENGTH_LONG).show()
                btnSignUp.isEnabled = true
            }
        }
    }
}