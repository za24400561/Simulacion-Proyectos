import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.OneShotBehaviour;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import javax.swing.JOptionPane;
import java.io.*;
import java.util.*;

/**
 * Agente Interfaz (Decisor): lee los datos clave=valor, infiere el enfoque
 * SIN calcular nada, delega por ACL punto a punto (sin DF) y muestra el resultado.
 * Argumento opcional: nombre del archivo (por defecto datos.properties).
 * Si el archivo no existe, abre un JOptionPane (pares separados por ;).
 */
public class InterfaceAgent extends Agent {
    private static final String CONV = "hands-on-7";

    @Override
    protected void setup() {
        final String archivo = (getArguments() != null && getArguments().length > 0)
                ? getArguments()[0].toString() : "datos.properties";
        addBehaviour(new OneShotBehaviour() {
            public void action() { ejecutar(archivo); }
        });
    }

    private void ejecutar(String archivo) {
        String entrada = leerEntrada(archivo);
        if (entrada == null || entrada.trim().isEmpty()) {
            System.out.println("[InterfaceAgent] No se recibieron datos."); doDelete(); return;
        }
        Map<String, String> datos = parse(entrada);
        System.out.println("[InterfaceAgent] Datos recibidos: " + datos);

        String destino = decidir(datos);
        if (destino == null) {
            System.out.println("[InterfaceAgent] No se pudo inferir el enfoque (se esperan X y Y, o bien N).");
            doDelete(); return;
        }
        System.out.println("[InterfaceAgent] Enfoque inferido -> delegando a " + destino);

        ACLMessage req = new ACLMessage(ACLMessage.REQUEST);
        req.addReceiver(new AID(destino, AID.ISLOCALNAME)); // punto a punto, sin Directory Facilitator
        req.setConversationId(CONV);
        req.setContent(aTexto(datos));
        send(req);

        ACLMessage resp = blockingReceive(MessageTemplate.and(
                MessageTemplate.MatchPerformative(ACLMessage.INFORM),
                MessageTemplate.MatchConversationId(CONV)), 15000);

        if (resp == null) {
            System.out.println("[InterfaceAgent] Sin respuesta de " + destino + " (¿está iniciado?).");
        } else {
            System.out.println("\n[InterfaceAgent] RESULTADO FINAL (de " + resp.getSender().getLocalName() + "):");
            System.out.println(resp.getContent());
        }
    }

    /** Regla de inferencia: X y Y -> predictivo; N sin Y -> estocástico. */
    private String decidir(Map<String, String> d) {
        boolean hayX = false;
        for (String k : d.keySet()) if (k.matches("X\\d*")) hayX = true;
        boolean hayY = d.containsKey("Y");
        if (hayX && hayY) return "PredictiveAgent";
        if (d.containsKey("N") && !hayY) return "StochasticAgent";
        return null;
    }

    private String leerEntrada(String archivo) {
        File f = new File(archivo);
        if (f.exists()) {
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new FileReader(f))) {
                String linea;
                while ((linea = br.readLine()) != null) {
                    linea = linea.trim();
                    if (linea.isEmpty() || linea.startsWith("#")) continue;
                    sb.append(linea).append(";");
                }
            } catch (IOException e) {
                System.out.println("Error leyendo archivo: " + e.getMessage());
                return null;
            }
            return sb.toString();
        }
        return JOptionPane.showInputDialog(null,
                "Ingresa los datos clave=valor separados por ;\nEj: X=1,2,3,4,5;Y=2.1,3.9,6.2,8.0,10.1",
                "Hands-on 7 - Agente Interfaz", JOptionPane.QUESTION_MESSAGE);
    }

    private Map<String, String> parse(String s) {
        Map<String, String> m = new LinkedHashMap<String, String>();
        for (String t : s.split("[;|\\n]")) {
            int i = t.indexOf('=');
            if (i > 0) m.put(t.substring(0, i).trim().toUpperCase(), t.substring(i + 1).trim());
        }
        return m;
    }

    private String aTexto(Map<String, String> d) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : d.entrySet())
            sb.append(e.getKey()).append("=").append(e.getValue()).append(";");
        return sb.toString();
    }
}
