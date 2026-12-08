package com.example.sistemadebodega;

import android.os.Bundle;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import java.util.ArrayList;

public class MqttActivity extends AppCompatActivity {

    private TextView tvEstado;
    private EditText etMensaje;
    private Button btnEnviar;
    private ListView lvMensajes;
    private ArrayList<String> mensajes = new ArrayList<>();
    private ArrayAdapter<String> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_matt);

        tvEstado = findViewById(R.id.tvEstadoMqtt);
        etMensaje = findViewById(R.id.etMensajeMqtt);
        btnEnviar = findViewById(R.id.btnEnviarMqtt);
        lvMensajes = findViewById(R.id.lvMensajesMqtt);

        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, mensajes);
        lvMensajes.setAdapter(adapter);

        mensajes.addAll(MqttHelper.getInstance().getHistorial());

        MqttHelper mqtt = MqttHelper.getInstance();
        mqtt.setListener(new MqttHelper.Listener() {
            @Override public void onEstado(String estado) {
                tvEstado.setText("Estado: " + estado);
            }
            @Override public void onMensaje(String topic, String mensaje) {
                mensajes.add(0, mensaje);
                adapter.notifyDataSetChanged();
            }
        });
        mqtt.conectar();

        btnEnviar.setOnClickListener(v -> {
            String texto = etMensaje.getText().toString().trim();
            if (texto.isEmpty()) {
                Toast.makeText(this, "Escribe un mensaje", Toast.LENGTH_SHORT).show();
                return;
            }
            mqtt.publicar(texto);
            etMensaje.setText("");
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        MqttHelper.getInstance().setListener(null);
    }
}