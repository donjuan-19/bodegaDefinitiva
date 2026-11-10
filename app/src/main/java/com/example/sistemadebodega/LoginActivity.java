package com.example.sistemadebodega;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.sistemadebodega.data.AppDatabase;
import com.example.sistemadebodega.model.Usuario;
import com.example.sistemadebodega.utils.PasswordUtils;
import com.example.sistemadebodega.utils.SessionManager;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;

public class LoginActivity extends AppCompatActivity {

    private EditText etUser, etPass;
    private Button btnLogin;
    private AppDatabase db;
    private SessionManager sessionManager;
    private DatabaseReference firebaseDb;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        // Si ya hay una sesión activa, redirigir directamente al Dashboard
        if (sessionManager.isLoggedIn()) {
            startActivity(new Intent(LoginActivity.this, DashboardActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_login);

        etUser = findViewById(R.id.etUser);
        etPass = findViewById(R.id.etPass);
        btnLogin = findViewById(R.id.btnLogin);

        db = AppDatabase.getDatabase(getApplicationContext());
        firebaseDb = FirebaseDatabase.getInstance().getReference();

        btnLogin.setOnClickListener(v -> {
            String username = etUser.getText().toString().trim();
            String password = etPass.getText().toString().trim();

            if (username.isEmpty() || password.isEmpty()) {
                Toast.makeText(LoginActivity.this, getString(R.string.msg_fill_fields), Toast.LENGTH_SHORT).show();
                return;
            }

            btnLogin.setEnabled(false);

            // Consultar la base de datos local fuera del hilo principal
            Executors.newSingleThreadExecutor().execute(() -> {
                Usuario usuario = db.usuarioDao().obtenerPorUsername(username);

                runOnUiThread(() -> {
                    if (usuario != null) {
                        // 1. Validar si el usuario está activo
                        if (usuario.activo == 0) {
                            btnLogin.setEnabled(true);
                            Toast.makeText(LoginActivity.this, getString(R.string.error_usuario_inactivo), Toast.LENGTH_LONG).show();
                            return;
                        }

                        // 2. Verificar la contraseña usando PasswordUtils
                        if (PasswordUtils.verifyPassword(password, usuario.password_hash)) {
                            // 3. Persistir la sesión localmente y obtener el rol
                            sessionManager.crearSesion(
                                    usuario.id_usuario,
                                    usuario.username,
                                    usuario.nombre_completo,
                                    usuario.id_rol
                            );

                            // 4. Registrar el acceso en Firebase Realtime Database y pasar al Dashboard
                            registrarAccesoEnFirebase(usuario);
                        } else {
                            btnLogin.setEnabled(true);
                            mostrarErrorCredenciales();
                        }
                    } else {
                        btnLogin.setEnabled(true);
                        mostrarErrorCredenciales();
                    }
                });
            });
        });
    }

    private void registrarAccesoEnFirebase(Usuario usuario) {
        Map<String, Object> datosAcceso = new HashMap<>();
        datosAcceso.put("id_usuario", usuario.id_usuario);
        datosAcceso.put("username", usuario.username);
        datosAcceso.put("nombre_completo", usuario.nombre_completo);
        datosAcceso.put("id_rol", usuario.id_rol);
        datosAcceso.put("ultimo_acceso", System.currentTimeMillis());

        firebaseDb.child("accesos")
                .child(usuario.username)
                .setValue(datosAcceso)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful() && task.getException() != null) {
                        Toast.makeText(
                                LoginActivity.this,
                                "Aviso Firebase: " + task.getException().getMessage(),
                                Toast.LENGTH_LONG
                        ).show();
                    }
                    irADashboard();
                });
    }

    private void irADashboard() {
        btnLogin.setEnabled(true);
        Intent intent = new Intent(LoginActivity.this, DashboardActivity.class);
        startActivity(intent);
        finish();
    }

    private void mostrarErrorCredenciales() {
        Toast.makeText(LoginActivity.this, getString(R.string.error_credenciales), Toast.LENGTH_SHORT).show();
        etPass.setText("");
        etPass.requestFocus();
    }
}