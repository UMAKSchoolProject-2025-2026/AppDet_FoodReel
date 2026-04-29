package com.example.foodreel.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.foodreel.R
import com.example.foodreel.feed.FeedActivity

class LoginActivity : AppCompatActivity() {

    // AppCompatActivity is the base class for all screens in Android
    // it gives you things like the toolbar and back button behavior

    private lateinit var etEmail: EditText
    private lateinit var etPassword: EditText
    private lateinit var btnLogin: Button
    private lateinit var tvGoToSignUp: TextView

    // lateinit means we promise to set these before using them
    // we can't set them here because the layout doesn't exist yet
    // it only exists after setContentView() is called in onCreate()

    private val authRepository by lazy { AuthRepository() }
    // we instantiate AuthRepository once here
    // the activity uses this to make auth calls
    // it doesn't talk to Supabase directly

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)
        // setContentView connects this Activity to the XML layout
        // after this line the views exist and we can find them

        // connect variables to the views in the layout using their IDs
        etEmail = findViewById(R.id.etEmail)
        etPassword = findViewById(R.id.etPassword)
        btnLogin = findViewById(R.id.btnLogin)
        tvGoToSignUp = findViewById(R.id.tvGoToSignUp)

        btnLogin.setOnClickListener {
            // setOnClickListener runs this block whenever the button is tapped
            handleLogin()
        }

        tvGoToSignUp.setOnClickListener {
            // navigate to SignUpActivity when they tap the text
            val intent = Intent(this, SignUpActivity::class.java)
            // Intent is Android's way of saying "go to this screen"
            // this = current Activity, SignUpActivity::class.java = destination
            startActivity(intent)
        }
    }

    private fun handleLogin() {
        val email = etEmail.text.toString().trim()
        val password = etPassword.text.toString().trim()
        // .text.toString() reads what the user typed as a String
        // .trim() removes any accidental spaces at the start or end

        // basic validation before sending anything to Supabase
        if (email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Please fill in all fields", Toast.LENGTH_SHORT).show()
            // Toast is a small popup message at the bottom of the screen
            // LENGTH_SHORT makes it disappear after about 2 seconds
            return
            // return stops the function here so we don't call Supabase
            // with empty fields
        }

        btnLogin.isEnabled = false
        // disable the button while the request is in progress
        // prevents the user from tapping it multiple times
        // and sending duplicate requests to Supabase

        authRepository.signIn(email, password) { success, errorMessage ->
            // this block runs after Supabase responds
            // success = true means login worked
            // errorMessage has the reason if it failed

            if (success) {
                Toast.makeText(this, "Welcome back!", Toast.LENGTH_SHORT).show()

                val intent = Intent(this, FeedActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                // FLAG_ACTIVITY_NEW_TASK + FLAG_ACTIVITY_CLEAR_TASK clears
                // the back stack so the user can't press back to get
                // back to the login screen after logging in
                startActivity(intent)
                finish()
                // finish() destroys LoginActivity so it's fully removed
                // from memory once we navigate away

            } else {
                Toast.makeText(this, errorMessage ?: "Login failed", Toast.LENGTH_LONG).show()
                // ?: "Login failed" is a fallback in case errorMessage is null
                btnLogin.isEnabled = true
                // re-enable the button so they can try again
            }
        }
    }
}