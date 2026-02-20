package pert;

import org.jgrapht.graph.SimpleDirectedGraph;

/**
 * Classe utilitaire pour les opérations sur le graphe PERT
 */
public class Utils {
    /**
     * Compte le nombre de tâches régulières (durée > 0) dans le graphe
     * @param graph Le graphe PERT
     * @return Le nombre de tâches régulières
     */
    public static int countRegularTasks(SimpleDirectedGraph<PertNode, PertEdge> graph) {
        int count = 0;
        for (PertEdge edge : graph.edgeSet()) {
            if (edge.getDuration() > 0) {
                count++;
            }
        }
        return count;
    }

    /**
     * Compte le nombre de tâches fictives (durée = 0) dans le graphe
     * @param graph Le graphe PERT
     * @return Le nombre de tâches fictives
     */
    public static int countFictionalTasks(SimpleDirectedGraph<PertNode, PertEdge> graph) {
        int count = 0;
        for (PertEdge edge : graph.edgeSet()) {
            if (edge.getDuration() == 0) {
                count++;
            }
        }
        return count;
    }
}
