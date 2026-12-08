package com.example.sistemadebodega;

import android.os.Handler;
import android.os.Looper;
import org.eclipse.paho.client.mqttv3.*;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MqttHelper {

    private static final String BROKER = "tcp://broker.emqx.io:1883";
    // Cambia el prefijo por algo único tuyo: el broker es público
    public static final String TOPIC = "bodega39224/eventos";

    public interface Listener {
        void onEstado(String estado);
        void onMensaje(String topic, String mensaje);
    }

    private static MqttHelper instance;
    private MqttClient client;
    private Listener listener;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final java.util.ArrayList<String> historial = new java.util.ArrayList<>();

    public java.util.ArrayList<String> getHistorial() { return historial; }

    public static synchronized MqttHelper getInstance() {
        if (instance == null) instance = new MqttHelper();
        return instance;
    }

    public void setListener(Listener l) { this.listener = l; }

    private void estado(String s) {
        main.post(() -> { if (listener != null) listener.onEstado(s); });
    }

    public void conectar() {
        executor.execute(() -> {
            try {
                if (client != null && client.isConnected()) {
                    estado("Conectado");
                    return;
                }
                client = new MqttClient(BROKER, "bodega_" + System.currentTimeMillis(),
                        new MemoryPersistence());
                MqttConnectOptions opts = new MqttConnectOptions();
                opts.setCleanSession(true);
                opts.setAutomaticReconnect(true);
                client.setCallback(new MqttCallbackExtended() {
                    @Override public void connectComplete(boolean reconnect, String uri) {
                        try { client.subscribe(TOPIC, 1); } catch (MqttException ignored) {}
                        estado("Conectado");
                    }
                    @Override public void connectionLost(Throwable cause) { estado("Desconectado"); }
                    @Override public void messageArrived(String topic, MqttMessage msg) {
                        String texto = new String(msg.getPayload());
                        main.post(() -> {
                            historial.add(0, texto);
                            if (listener != null) listener.onMensaje(topic, texto);
                        });
                    }
                    @Override public void deliveryComplete(IMqttDeliveryToken token) {}
                });
                client.connect(opts);
                client.subscribe(TOPIC, 1);
                estado("Conectado");
            } catch (MqttException e) {
                estado("Error: " + e.getMessage());
            }
        });
    }

    public void publicar(String mensaje) {
        executor.execute(() -> {
            try {
                if (client == null || !client.isConnected()) {
                    conectar();
                    Thread.sleep(1500);
                }
                MqttMessage m = new MqttMessage(mensaje.getBytes());
                m.setQos(1);
                client.publish(TOPIC, m);
            } catch (Exception e) {
                estado("Error al publicar: " + e.getMessage());
            }
        });
    }
}