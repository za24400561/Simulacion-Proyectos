import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import java.util.*;

/**
 * Agente Estocástico: Monte Carlo Hit-or-Miss para estimar la energía total (Joules)
 * E = integral de P(t) dt en [t_min, t_max]. Parámetros: N, t_min, t_max, P_max.
 */
public class StochasticAgent extends Agent {

    /**
     * Potencia instantánea P(t) en watts.
     * SUPUESTO: semionda senoidal que alcanza P_max a la mitad del intervalo.
     * Sustituye esta función por la P(t) que se vio en clase si es distinta.
     */
    static double potencia(double t, double tMin, double tMax, double pMax) {
        return pMax * Math.sin(Math.PI * (t - tMin) / (tMax - tMin));
    }

    @Override
    protected void setup() {
        System.out.println("[StochasticAgent] listo y esperando solicitudes.");
        addBehaviour(new CyclicBehaviour() {
            public void action() {
                ACLMessage msg = myAgent.receive(MessageTemplate.MatchPerformative(ACLMessage.REQUEST));
                if (msg == null) { block(); return; }
                System.out.println("[StochasticAgent] REQUEST recibido de " + msg.getSender().getLocalName());
                ACLMessage reply = msg.createReply();
                reply.setPerformative(ACLMessage.INFORM);
                try {
                    reply.setContent(simular(msg.getContent()));
                } catch (Exception e) {
                    reply.setContent("ERROR en el agente estocástico: " + e.getMessage());
                }
                myAgent.send(reply);
            }
        });
    }

    static String simular(String contenido) {
        Map<String, String> d = new HashMap<String, String>();
        for (String t : contenido.split("[;|\\n]")) {
            int i = t.indexOf('=');
            if (i > 0) d.put(t.substring(0, i).trim().toUpperCase(), t.substring(i + 1).trim());
        }
        for (String req : new String[]{"N", "T_MIN", "T_MAX", "P_MAX"})
            if (!d.containsKey(req)) throw new IllegalArgumentException("Falta el parámetro " + req + ".");

        int n = (int) Double.parseDouble(d.get("N"));
        double tMin = Double.parseDouble(d.get("T_MIN"));
        double tMax = Double.parseDouble(d.get("T_MAX"));
        double pMax = Double.parseDouble(d.get("P_MAX"));

        Random rnd = new Random();
        int hits = 0;
        for (int i = 0; i < n; i++) {
            double t = tMin + rnd.nextDouble() * (tMax - tMin);
            double p = rnd.nextDouble() * pMax;
            if (p <= potencia(t, tMin, tMax, pMax)) hits++; // hit: el punto cae bajo la curva
        }
        double area = (tMax - tMin) * pMax;
        double energia = area * hits / n;

        return String.format(Locale.US,
            "=== Monte Carlo Hit-or-Miss ===%n"
          + "Ensayos N = %d | aciertos = %d | área del rectángulo = %.2f%n"
          + "Energía total estimada = %.2f J", n, hits, area, energia);
    }
}
