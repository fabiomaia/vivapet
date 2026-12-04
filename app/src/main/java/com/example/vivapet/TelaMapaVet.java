package com.example.vivapet;

import android.Manifest;
import android.content.Intent; // IMPORT ADICIONADO PARA O CHAT
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import com.android.volley.NoConnectionError;
import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.TimeoutError;
import com.android.volley.VolleyError;
import com.android.volley.toolbox.JsonObjectRequest;
import com.android.volley.toolbox.Volley;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.Map;

public class TelaMapaVet extends AppCompatActivity implements OnMapReadyCallback {

    private GoogleMap mMap;
    private FusedLocationProviderClient fusedLocationClient;
    private static final int LOCATION_REQUEST_CODE = 100;
    private static final String API_KEY = "AIzaSyAL44wTZo07QCuqGIHRl-o2_FUUNR2jVCY"; // Não pode ir pro Github oou repositórios públicos!

    private LatLng ultimaPosicaoBuscada;

    //Lista na memória para guardar os IDs das clínicas que já estão no mapa
    private final Map<String, Marker> marcadoresExistentes = new HashMap<>();

    // RNF004: indicação de consulta em andamento
    private View painelCarregando;
    private TextView txtCarregando;
    private int consultasEmAndamento = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.tela_mapa_vet);

        painelCarregando = findViewById(R.id.painelCarregando);
        txtCarregando = findViewById(R.id.txtCarregando);
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager()
                .findFragmentById(R.id.map);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }
    }

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        mMap = googleMap;
        enableMyLocation();

        mMap.setOnCameraIdleListener(new GoogleMap.OnCameraIdleListener() {
            @Override
            public void onCameraIdle() {
                LatLng novaPosicao = mMap.getCameraPosition().target;

                if (ultimaPosicaoBuscada == null) {
                    ultimaPosicaoBuscada = novaPosicao;
                    buscarClinicasVeterinarias(novaPosicao.latitude, novaPosicao.longitude);
                    return;
                }

                float[] resultadosDistancia = new float[1];
                Location.distanceBetween(
                        ultimaPosicaoBuscada.latitude, ultimaPosicaoBuscada.longitude,
                        novaPosicao.latitude, novaPosicao.longitude,
                        resultadosDistancia
                );

                // Mantemos o raio de 500 metros para buscar novos locais ao arrastar
                if (resultadosDistancia[0] > 500) {
                    ultimaPosicaoBuscada = novaPosicao;
                    buscarClinicasVeterinarias(novaPosicao.latitude, novaPosicao.longitude);
                }
            }
        });

        mMap.setOnInfoWindowClickListener(new GoogleMap.OnInfoWindowClickListener() {
            @Override
            public void onInfoWindowClick(@NonNull Marker marker) {
                String placeId = (String) marker.getTag();
                if (placeId != null) {
                    buscarDetalhesDaClinica(placeId);
                }
            }
        });
    }

    private void enableMyLocation() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, LOCATION_REQUEST_CODE);
            return;
        }
        mMap.setMyLocationEnabled(true);

        fusedLocationClient.getLastLocation().addOnSuccessListener(this, location -> {
            if (location != null) {
                LatLng currentLatLng = new LatLng(location.getLatitude(), location.getLongitude());
                mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(currentLatLng, 14f));

                ultimaPosicaoBuscada = currentLatLng;
                buscarClinicasVeterinarias(location.getLatitude(), location.getLongitude());
            } else {
                // UC005 E2: permissão concedida, mas sem posição disponível
                Toast.makeText(this, "Não foi possível obter sua localização. As clínicas são buscadas "
                        + "pela área exibida no mapa.", Toast.LENGTH_LONG).show();
            }
        });
    }

    // ------------------------------------------------------------------
    // RNF004 (indicação de processamento) e RNF007 (falha externa x falha local)
    // ------------------------------------------------------------------
    private void inicioConsulta(String texto) {
        consultasEmAndamento++;
        txtCarregando.setText(texto);
        painelCarregando.setVisibility(View.VISIBLE);
    }

    private void fimConsulta() {
        consultasEmAndamento = Math.max(0, consultasEmAndamento - 1);
        if (consultasEmAndamento == 0) painelCarregando.setVisibility(View.GONE);
    }

    /** Mensagem para falha de comunicação com o Google: separa falta de internet de serviço indisponível. */
    private void avisarFalhaServico(VolleyError erro, String oQue, Runnable tentarDeNovo) {
        if (erro instanceof NoConnectionError || erro instanceof TimeoutError) {
            mostrarErro("Sem conexão com a internet",
                    "Não foi possível " + oQue + " porque o aparelho está sem internet. "
                    + "Seus pets, vacinas e agendamentos salvos no aparelho continuam disponíveis.",
                    tentarDeNovo);
        } else {
            mostrarErro("Serviço de clínicas indisponível",
                    "O serviço de clínicas do Google não está respondendo no momento: não foi possível "
                    + oQue + ". Seus dados salvos no aparelho não foram afetados.",
                    tentarDeNovo);
        }
    }

    /** Resposta recebida, mas com status de erro do Google Places (chave, cota, etc.). */
    private void avisarStatusServico(String status, String oQue, Runnable tentarDeNovo) {
        Log.e("PLACES_API", "Status: " + status);
        mostrarErro("Serviço de clínicas indisponível",
                "O serviço de clínicas do Google não respondeu corretamente (" + status
                + "): não foi possível " + oQue + ". Seus dados salvos no aparelho não foram afetados.",
                tentarDeNovo);
    }

    // Um único diálogo por vez, para não empilhar avisos quando várias buscas falham juntas
    private AlertDialog dialogoErro;

    private void mostrarErro(String titulo, String mensagem, Runnable tentarDeNovo) {
        if (isFinishing()) return;
        if (dialogoErro != null && dialogoErro.isShowing()) dialogoErro.dismiss();
        dialogoErro = new AlertDialog.Builder(this)
                .setTitle(titulo)
                .setMessage(mensagem)
                .setPositiveButton("Tentar novamente", (d, w) -> tentarDeNovo.run())
                .setNegativeButton("Fechar", null)
                .show();
    }

    private void buscarClinicasVeterinarias(double lat, double lng) {
        if (mMap == null) return;

        String url = "https://maps.googleapis.com/maps/api/place/nearbysearch/json?" +
                "location=" + lat + "," + lng +
                "&radius=5000" +
                // KEYWORD para localizar clínicas VET próximas
                "&type=veterinary_care" +
                "&key=" + API_KEY;

        inicioConsulta("Buscando clínicas…");
        RequestQueue queue = Volley.newRequestQueue(this);
        JsonObjectRequest request = new JsonObjectRequest(Request.Method.GET, url, null,
                response -> {
                    fimConsulta();
                    try {
                        String status = response.optString("status", "UNKNOWN");

                        if (status.equals("ZERO_RESULTS")) {
                            // UC004 E1: consulta sem resultados
                            if (marcadoresExistentes.isEmpty()) {
                                Toast.makeText(this, "Nenhuma clínica veterinária encontrada nesta área. "
                                        + "Arraste o mapa para buscar em outro local.", Toast.LENGTH_LONG).show();
                            }
                        } else if (!status.equals("OK")) {
                            avisarStatusServico(status, "buscar as clínicas",
                                () -> buscarClinicasVeterinarias(lat, lng));
                        }

                        if (status.equals("OK")) {
                            JSONArray results = response.getJSONArray("results");

                            // Pinos não sumirem!

                            for (int i = 0; i < results.length(); i++) {
                                JSONObject place = results.getJSONObject(i);
                                String placeId = place.getString("place_id");

                                // NOVIDADE: Se a clínica já foi desenhada no mapa antes, pula ela!
                                if (marcadoresExistentes.containsKey(placeId)) {
                                    continue;
                                }

                                JSONObject locationObj = place.getJSONObject("geometry").getJSONObject("location");
                                double placeLat = locationObj.getDouble("lat");
                                double placeLng = locationObj.getDouble("lng");
                                String placeName = place.getString("name");
                                String placeVicinity = place.optString("vicinity", "");

                                LatLng placeLatLng = new LatLng(placeLat, placeLng);

                                Marker marker = mMap.addMarker(new MarkerOptions()
                                        .position(placeLatLng)
                                        .title(placeName)
                                        .snippet(placeVicinity));

                                if (marker != null) {
                                    marker.setTag(placeId);
                                    // Salva o marcador na nossa lista de controle
                                    marcadoresExistentes.put(placeId, marker);
                                }
                            }
                        }
                    } catch (JSONException e) {
                        Log.e("PLACES_API", "Resposta inválida na busca", e);
                        avisarStatusServico("resposta inválida", "buscar as clínicas",
                                () -> buscarClinicasVeterinarias(lat, lng));
                    }
                },
                error -> {
                    // UC004 E2 / RNF007
                    fimConsulta();
                    Log.e("PLACES_API", "Erro na busca: " + error.toString());
                    avisarFalhaServico(error, "buscar as clínicas",
                                () -> buscarClinicasVeterinarias(lat, lng));
                });

        queue.add(request);
    }

    private void buscarDetalhesDaClinica(String placeId) {
        String url = "https://maps.googleapis.com/maps/api/place/details/json?" +
                "place_id=" + placeId +
                "&fields=name,formatted_phone_number,opening_hours" +
                "&language=pt-BR" +
                "&key=" + API_KEY;

        inicioConsulta("Carregando dados da clínica…");
        RequestQueue queue = Volley.newRequestQueue(this);
        JsonObjectRequest request = new JsonObjectRequest(Request.Method.GET, url, null,
                response -> {
                    fimConsulta();
                    if (mMap == null) return;

                    try {
                        String status = response.optString("status", "UNKNOWN");
                        if (!status.equals("OK")) {
                            avisarStatusServico(status, "carregar os dados da clínica",
                                () -> buscarDetalhesDaClinica(placeId));
                        }
                        if (status.equals("OK")) {
                            JSONObject result = response.getJSONObject("result");

                            String nome = result.getString("name");
                            String telefone = result.optString("formatted_phone_number", "Telefone não disponível");

                            StringBuilder horariosText = new StringBuilder();
                            if (result.has("opening_hours")) {
                                JSONArray weekdayText = result.getJSONObject("opening_hours").getJSONArray("weekday_text");
                                for (int i = 0; i < weekdayText.length(); i++) {
                                    horariosText.append(weekdayText.getString(i)).append("\n");
                                }
                            } else {
                                horariosText.append("Horário de funcionamento não informado.");
                            }

                            // --- INÍCIO DA MODIFICAÇÃO DO BOTÃO FALE CONOSCO E AGENDAR ---
                            new AlertDialog.Builder(TelaMapaVet.this)
                                    .setTitle(nome)
                                    .setMessage("📞 Telefone:\n" + telefone + "\n\n⏰ Horários:\n" + horariosText.toString())
                                    .setPositiveButton("FALE CONOSCO", (dialog, which) -> {
                                        Intent intent = new Intent(TelaMapaVet.this, ChatActivity.class);
                                        intent.putExtra("NOME_PETSHOP", nome);
                                        startActivity(intent);
                                    })
                                    // Dentro do método buscarDetalhesDaClinica
                                    .setNegativeButton("AGENDAR HORÁRIO", (dialog, which) -> {
                                        Intent intent = new Intent(TelaMapaVet.this, AgendaActivity.class);

                                        // Você precisa receber o userId que veio da tela anterior e passar pra frente
                                        int userId = getIntent().getIntExtra("userId", -1);
                                        intent.putExtra("userId", userId); // <--- ESSA É A LINHA NOVA!

                                        intent.putExtra("CLINICA_ID", placeId);
                                        intent.putExtra("NOME_CLINICA", nome);
                                        startActivity(intent);
                                    })
                                    .setNeutralButton("FECHAR", (dialog, which) -> dialog.dismiss())
                                    .setCancelable(true)
                                    .show();
                            // --- FIM DA MODIFICAÇÃO ---
                        }
                    } catch (JSONException e) {
                        Log.e("PLACES_API", "Resposta inválida nos detalhes", e);
                        avisarStatusServico("resposta inválida", "carregar os dados da clínica",
                                () -> buscarDetalhesDaClinica(placeId));
                    }
                },
                error -> {
                    // UC009 E2 / RNF007
                    fimConsulta();
                    Log.e("PLACES_API", "Erro nos detalhes: " + error.toString());
                    avisarFalhaServico(error, "carregar os dados da clínica",
                                () -> buscarDetalhesDaClinica(placeId));
                });

        queue.add(request);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_REQUEST_CODE && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            enableMyLocation();
        } else if (requestCode == LOCATION_REQUEST_CODE) {
            // UC005 E1: permissão negada
            Toast.makeText(this, "Permissão de localização negada: o mapa não mostra sua posição. "
                    + "As clínicas são buscadas pela área exibida no mapa.", Toast.LENGTH_LONG).show();
        }
    }
}