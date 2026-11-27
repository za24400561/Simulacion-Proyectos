# Hands-on 7 – Sistema Multiagente de Simulación en JADE

Tres agentes con comunicación punto a punto (ACLMessage REQUEST / INFORM), sin Directory Facilitator.

| Agente | Función |
|---|---|
| `InterfaceAgent` (Decisor) | Lee `clave=valor` (archivo o JOptionPane), infiere el enfoque sin calcular y delega |
| `PredictiveAgent` | SLR, MLR o PR; imprime la ecuación y 5 predicciones |
| `StochasticAgent` | Monte Carlo Hit-or-Miss; imprime la energía total estimada en Joules |

## Regla de inferencia del Decisor
- Detecta vectores `X` y `Y` → `PredictiveAgent`
- Detecta ensayos `N` sin `Y` → `StochasticAgent`

## Compilar (Windows, cmd, desde esta carpeta)
```
mkdir bin
javac -cp jade.jar -d bin InterfaceAgent\*.java PredictiveAgent\*.java StochasticAgent\*.java
```

## Ejecutar
El `InterfaceAgent` va al final para que los otros dos ya existan cuando envíe el mensaje.
```
java -cp jade.jar;bin jade.Boot -agents "PredictiveAgent:PredictiveAgent;StochasticAgent:StochasticAgent;InterfaceAgent:InterfaceAgent(datos_slr.properties)"
```
Cambia el archivo del argumento por `datos_pr.properties`, `datos_mlr.properties` o `datos_estocastico.properties`.
Si el archivo no existe, se abre un cuadro de diálogo: escribe `X=1,2,3,4,5;Y=2.1,3.9,6.2,8.0,10.1`.

## Notas
- MLR con `X1=1,2,3` y `X2=10,20,30` es singular porque X2 = 10·X1 (colineales); el agente lo avisa. Para ese ejemplo usa `grado=2` (PR) o datos no colineales (`datos_mlr.properties`).
- La función P(t) del agente estocástico es un supuesto (semionda senoidal); cámbiala por la vista en clase si es distinta.

## Guion para el video (2–4 min)
1. Objetivo y arquitectura de los 3 agentes.
2. Cómo infiere el Decisor (X y Y vs. N).
3. Demo con SLR y con Hit-or-Miss: mostrar ecuación, 5 predicciones y energía en J.
4. Recorrido rápido por el código: `send()`/`receive()` con `ACLMessage`.
