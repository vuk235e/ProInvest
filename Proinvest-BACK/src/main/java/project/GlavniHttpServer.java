package project;

import com.google.gson.Gson;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import org.kie.api.KieServices;
import org.kie.api.runtime.KieContainer;
import org.kie.api.runtime.KieSession;

public class GlavniHttpServer {

    public static void main(String[] args) throws IOException {
    	
    	/*
    	KieServices ks = KieServices.Factory.get();
        KieContainer kContainer = ks.getKieClasspathContainer();
        KieSession kSession = kContainer.newKieSession("ksession-rules");
        System.out.println("=== DIJAGNOSTIKA DROOLSA ===");
        System.out.println("Broj učitanih paketa pravila: " + kSession.getKieBase().getKiePackages().size());
        kSession.getKieBase().getKiePackages().forEach(p -> {
            System.out.println("Učitan paket: " + p.getName() + " sa " + p.getRules().size() + " pravila.");
        });
        System.out.println("============================\n");
        
        PreporukaGradnje preporuka = new PreporukaGradnje();
        ParcelaInput unos = new ParcelaInput();
        unos.setUrbanistickaZona("CENTAR");
        unos.setPovrsinaParcele(1000);
        unos.setSirinaPristupneUlice(10);
        unos.setPreferiraParkingNaTlu(false);
        unos.setStabilnostTerena("STABILAN");
        unos.setZeliLokaleUPrizemlju(true);
        unos.setParkingNormativ(1.2);
        unos.setPovrsinaLokala(50);
        
        kSession.insert(unos);
        kSession.insert(preporuka);
        kSession.fireAllRules();
        System.out.println(unos.getIndeksIzgradjenosti());
        System.out.println(preporuka.toString());
        kSession.dispose();
    	
    	
    	*/
        int port = 8080;
        
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        
        server.createContext("/api/provera", new ParcelaHandler());
        
        server.setExecutor(null); 
        server.start();
        
        System.out.println("PROINVEST BACKEND JE ONLINE");
        System.out.println("Backend sluša na: http://localhost:" + port + "/api/provera");
        System.out.println("Spreman za prihvatanje JSON zahteva sa frontenda..."); 
    }

    static class ParcelaHandler implements HttpHandler {
        private final DroolsService droolsService = new DroolsService();
        private final Gson gson = new Gson(); 

        @Override
        public void handle(HttpExchange exchange) throws IOException {
            // Omogućavamo CORS (da frontend sa bilo kog porta može da pošalje zahtev)
            exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
            exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "POST, OPTIONS");
            exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type,Authorization");

            // Odgovor na "OPTIONS" pre-flight zahtev sa frontenda
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }

            // Obrada isključivo POST zahteva
            if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                try {
                    // 1. Čitanje sirovog JSON teksta iz tela HTTP zahteva
                    InputStream inputStream = exchange.getRequestBody();
                    String jsonZahtev = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
                    
                    System.out.println("\n[SERVER]: Stigao sirovi JSON sa frontenda.");

                    // 2. Pretvaranje JSON stringa direktno u ParcelaInput objekat
                    ParcelaInput inputPodaci = gson.fromJson(jsonZahtev, ParcelaInput.class);
                    System.out.println("[SERVER]: Uspešno mapirana zona: " + inputPodaci.getUrbanistickaZona());

                    // 3. Prosleđivanje objekta u Drools servis na obradu
                    PreporukaGradnje resenje = droolsService.pokreniPravila(inputPodaci);
                    System.out.println("[SERVER]: Drools pravila uspešno izvršena.");

                    // 4. GSON Magija 2: Pretvaranje rezultata (PreporukaGradnje) nazad u JSON string
                    String jsonOdgovor = gson.toJson(resenje);

                    // 5. Slanje odgovora nazad klijentu (Frontend-u)
                    byte[] responseBytes = jsonOdgovor.getBytes(StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
                    exchange.sendResponseHeaders(200, responseBytes.length);
                    
                    OutputStream outputStream = exchange.getResponseBody();
                    outputStream.write(responseBytes);
                    outputStream.flush();
                    outputStream.close();
                    
                    System.out.println("[SERVER]: JSON odgovor poslat nazad.");

                } catch (Exception e) {
                    System.err.println("[GREŠKA]: Problem tokom obrade: " + e.getMessage());
                    e.printStackTrace();
                    
                    // U slučaju pucanja, ručno sklapamo jednostavnu JSON poruku o grešci
                    String greskaPoruka = "{\"error\": \"Greška na serveru: " + e.getMessage() + "\"}";
                    byte[] greskaBytes = greskaPoruka.getBytes(StandardCharsets.UTF_8);
                    
                    exchange.getResponseHeaders().set("Content-Type", "application/json");
                    exchange.sendResponseHeaders(500, greskaBytes.length);
                    OutputStream os = exchange.getResponseBody();
                    os.write(greskaBytes);
                    os.close();
                }
            } else {
                // Za sve ostale metode (GET, PUT, DELETE...) vraćamo 405 Method Not Allowed
                String odbijenica = "{\"error\": \"Dozvoljen je samo POST metod.\"}";
                byte[] odbijenicaBytes = odbijenica.getBytes(StandardCharsets.UTF_8);
                
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(405, odbijenicaBytes.length);
                OutputStream os = exchange.getResponseBody();
                os.write(odbijenicaBytes);
                os.close();
            }
        }
    
}
 
}