package com.example.trackifyandroidstudio

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class LoginActivity : AppCompatActivity() {

    private lateinit var sessionManager: SessionManager

    override fun onCreate(savedInstanceState: Bundle?) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
        super.onCreate(savedInstanceState)

        sessionManager = SessionManager(this)

        if (sessionManager.obtenerToken() != null) {
            irAMainActivity()
            return
        }

        setContentView(R.layout.activity_login)

        findViewById<android.widget.TextView>(R.id.tvIrARegistro).setOnClickListener {
            startActivity(Intent(this, RegistroActivity::class.java))
        }

        val etEmail = findViewById<EditText>(R.id.etEmail)
        val etPassword = findViewById<EditText>(R.id.etPassword)
        val btnEntrar = findViewById<Button>(R.id.btnEntrar)

        btnEntrar.setOnClickListener {
            val email = etEmail.text.toString().trim()
            val password = etPassword.text.toString().trim()

            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Rellena correo y contraseña", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            btnEntrar.isEnabled = false
            btnEntrar.text = "Conectando..."

            RetrofitClient.api.login(LoginRequest(email, password)).enqueue(object : Callback<AuthResponse> {
                override fun onResponse(call: Call<AuthResponse>, response: Response<AuthResponse>) {
                    btnEntrar.isEnabled = true
                    btnEntrar.text = "ENTRAR"

                    if (response.isSuccessful && response.body() != null) {
                        val datos = response.body()!!
                        sessionManager.guardarSesion(datos.token, datos.nombre, datos.email)
                        Toast.makeText(this@LoginActivity, "¡Bienvenido, ${datos.nombre}!", Toast.LENGTH_SHORT).show()
                        irAMainActivity()
                    } else {
                        Toast.makeText(this@LoginActivity, "Correo o contraseña incorrectos", Toast.LENGTH_LONG).show()
                    }
                }

                override fun onFailure(call: Call<AuthResponse>, t: Throwable) {
                    btnEntrar.isEnabled = true
                    btnEntrar.text = "ENTRAR"
                    Toast.makeText(this@LoginActivity, "Error de red: ${t.message}", Toast.LENGTH_LONG).show()
                }
            })
        }
    }

    private fun irAMainActivity() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}