import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import java.util.*;

/**
 * Agente de Análisis Predictivo: ofrece SLR, MLR y PR.
 * Recibe un REQUEST con pares clave=valor, ajusta el modelo, imprime la
 * ecuación y 5 predicciones, y responde con un INFORM.
 */
public class PredictiveAgent extends Agent {
    private static final int NUM_PRED = 5;

    @Override
    protected void setup() {
        System.out.println("[PredictiveAgent] listo y esperando solicitudes.");
        addBehaviour(new CyclicBehaviour() {
            public void action() {
                ACLMessage msg = myAgent.receive(MessageTemplate.MatchPerformative(ACLMessage.REQUEST));
                if (msg == null) { block(); return; }
                System.out.println("[PredictiveAgent] REQUEST recibido de " + msg.getSender().getLocalName());
                ACLMessage reply = msg.createReply();
                reply.setPerformative(ACLMessage.INFORM);
                try {
                    reply.setContent(analizar(msg.getContent()));
                } catch (Exception e) {
                    reply.setContent("ERROR en el agente predictivo: " + e.getMessage());
                }
                myAgent.send(reply);
            }
        });
    }

    // ---------- Lógica (estática para poder probarla sin JADE) ----------
    static String analizar(String contenido) {
        Map<String, String> d = parse(contenido);
        if (!d.containsKey("Y")) throw new IllegalArgumentException("Falta el vector Y.");
        double[] y = vec(d.get("Y"));

        List<String> nombres = new ArrayList<String>();
        for (String k : d.keySet()) if (k.matches("X\\d*")) nombres.add(k);
        Collections.sort(nombres);
        if (nombres.isEmpty()) throw new IllegalArgumentException("Falta al menos un vector X.");

        double[][] xs = new double[nombres.size()][];
        for (int j = 0; j < xs.length; j++) {
            xs[j] = vec(d.get(nombres.get(j)));
            if (xs[j].length != y.length)
                throw new IllegalArgumentException(nombres.get(j) + " y Y tienen distinta longitud.");
        }

        String modelo;
        int grado = 0;
        if (d.containsKey("GRADO")) { modelo = "Regresión Polinomial (PR)"; grado = (int) Double.parseDouble(d.get("GRADO")); }
        else if (xs.length >= 2)    { modelo = "Regresión Lineal Múltiple (MLR)"; }
        else                        { modelo = "Regresión Lineal Simple (SLR)"; }

        int n = y.length;
        int k = (grado > 0) ? grado + 1 : xs.length + 1; // número de coeficientes
        if (n < k) throw new IllegalArgumentException("Se necesitan al menos " + k + " datos para ajustar " + modelo + ".");

        double[][] A = new double[n][k];
        for (int i = 0; i < n; i++) A[i] = fila(xs, i, grado);

        double[] b;
        try {
            b = minimosCuadrados(A, y);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("El sistema es singular: las variables X son linealmente dependientes "
                    + "(colineales). Cambia los datos o agrega grado=2 para usar PR.");
        }

        // R^2
        double media = 0; for (double v : y) media += v; media /= n;
        double sse = 0, sst = 0;
        for (int i = 0; i < n; i++) {
            double est = dot(A[i], b);
            sse += (y[i] - est) * (y[i] - est);
            sst += (y[i] - media) * (y[i] - media);
        }
        double r2 = (sst == 0) ? 1.0 : 1.0 - sse / sst;

        StringBuilder sb = new StringBuilder();
        sb.append("=== ").append(modelo).append(" ===\n");
        sb.append("Ecuación: ").append(ecuacion(b, nombres, grado)).append("\n");
        sb.append(String.format(Locale.US, "R^2 = %.4f%n", r2));
        sb.append("Predicciones (").append(NUM_PRED).append("):\n");

        // Los valores futuros de X continúan con el mismo paso que tienen los últimos datos
        double[][] ult = new double[xs.length][2];
        for (int j = 0; j < xs.length; j++) {
            ult[j][0] = xs[j][n - 1];
            ult[j][1] = (n >= 2) ? xs[j][n - 1] - xs[j][n - 2] : 1.0;
        }
        for (int p = 1; p <= NUM_PRED; p++) {
            double[] xn = new double[xs.length];
            StringBuilder ent = new StringBuilder();
            for (int j = 0; j < xs.length; j++) {
                xn[j] = ult[j][0] + p * ult[j][1];
                ent.append(nombres.get(j)).append("=").append(String.format(Locale.US, "%.2f", xn[j])).append(" ");
            }
            double yp = dot(filaNueva(xn, grado), b);
            sb.append(String.format(Locale.US, "  %d) %s=> Y = %.4f%n", p, ent, yp));
        }
        return sb.toString();
    }

    private static double[] fila(double[][] xs, int i, int grado) {
        double[] x = new double[xs.length];
        for (int j = 0; j < xs.length; j++) x[j] = xs[j][i];
        return filaNueva(x, grado);
    }

    private static double[] filaNueva(double[] x, int grado) {
        if (grado > 0) { // polinomial sobre la primera variable
            double[] f = new double[grado + 1];
            for (int g = 0; g <= grado; g++) f[g] = Math.pow(x[0], g);
            return f;
        }
        double[] f = new double[x.length + 1];
        f[0] = 1;
        for (int j = 0; j < x.length; j++) f[j + 1] = x[j];
        return f;
    }

    private static String ecuacion(double[] b, List<String> nombres, int grado) {
        StringBuilder s = new StringBuilder("Y = ");
        for (int i = 0; i < b.length; i++) {
            String term;
            if (i == 0) term = "";
            else if (grado > 0) term = (i == 1) ? "*" + nombres.get(0) : "*" + nombres.get(0) + "^" + i;
            else term = "*" + nombres.get(i - 1);
            if (i == 0) s.append(String.format(Locale.US, "%.4f", b[i]));
            else s.append(String.format(Locale.US, " %s %.4f%s", b[i] < 0 ? "-" : "+", Math.abs(b[i]), term));
        }
        return s.toString();
    }

    /** Mínimos cuadrados: resuelve (A^T A) b = A^T y por eliminación de Gauss con pivoteo parcial. */
    private static double[] minimosCuadrados(double[][] A, double[] y) {
        int n = A.length, k = A[0].length;
        double[][] M = new double[k][k + 1];
        double max = 0;
        for (int r = 0; r < k; r++) {
            for (int c = 0; c < k; c++) {
                double s = 0; for (int i = 0; i < n; i++) s += A[i][r] * A[i][c];
                M[r][c] = s; max = Math.max(max, Math.abs(s));
            }
            double s = 0; for (int i = 0; i < n; i++) s += A[i][r] * y[i];
            M[r][k] = s;
        }
        for (int col = 0; col < k; col++) {
            int piv = col;
            for (int r = col + 1; r < k; r++) if (Math.abs(M[r][col]) > Math.abs(M[piv][col])) piv = r;
            if (Math.abs(M[piv][col]) < 1e-9 * Math.max(1.0, max)) throw new ArithmeticException("singular");
            double[] t = M[col]; M[col] = M[piv]; M[piv] = t;
            for (int r = col + 1; r < k; r++) {
                double f = M[r][col] / M[col][col];
                for (int c = col; c <= k; c++) M[r][c] -= f * M[col][c];
            }
        }
        double[] b = new double[k];
        for (int r = k - 1; r >= 0; r--) {
            double s = M[r][k];
            for (int c = r + 1; c < k; c++) s -= M[r][c] * b[c];
            b[r] = s / M[r][r];
        }
        return b;
    }

    private static double dot(double[] a, double[] b) { double s = 0; for (int i = 0; i < a.length; i++) s += a[i] * b[i]; return s; }

    static double[] vec(String s) {
        String[] p = s.trim().split("\\s*,\\s*");
        double[] v = new double[p.length];
        for (int i = 0; i < p.length; i++) v[i] = Double.parseDouble(p[i]);
        return v;
    }

    static Map<String, String> parse(String s) {
        Map<String, String> m = new LinkedHashMap<String, String>();
        for (String t : s.split("[;|\\n]")) {
            int i = t.indexOf('=');
            if (i > 0) m.put(t.substring(0, i).trim().toUpperCase(), t.substring(i + 1).trim());
        }
        return m;
    }
}
