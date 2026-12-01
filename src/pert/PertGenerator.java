package pert;

import java.util.*;
import org.jgrapht.graph.SimpleDirectedGraph;

/** Génère et analyse un graphe PERT orienté de 1 vers N. */
public class PertGenerator {
    private final int nbNoeuds, nbTachesReelles, nbTachesFictives, dureeMax;
    private final Random alea = new Random();

    public final Map<Integer, Set<Integer>> arcsReels = new HashMap<>(), arcsFictifs = new HashMap<>();
    public final Map<Integer, List<String>> nomsSuccReels = new HashMap<>(), nomsPredReels = new HashMap<>();

    private final SimpleDirectedGraph<PertNode, PertEdge> graphe = new SimpleDirectedGraph<>(PertEdge.class);
    private final Map<Integer, PertNode> noeuds = new HashMap<>();
    private final Map<String, Set<String>> tablePrecedences = new HashMap<>();
    private int idxTache;

    public PertGenerator(int nbNodes, int nbTasks, int nbFictionalTasks, int maxDuration) {
        if (nbNodes < 2 || nbTasks < 0 || nbFictionalTasks < 0 || maxDuration < 1
                || nbFictionalTasks > nbTasks)
            throw new IllegalArgumentException("Paramètres PERT invalides");

        long total = (long) nbTasks + nbFictionalTasks;
        long maxArcs = (long) nbNodes * (nbNodes - 1) / 2;
        if (total < nbNodes - 1)
            throw new IllegalArgumentException("Il faut au moins nbNodes - 1 tâches pour relier tous les nœuds");
        if (total > maxArcs)
            throw new IllegalArgumentException("Le nombre total de tâches dépasse le nombre d'arcs possibles");

        nbNoeuds = nbNodes;
        nbTachesReelles = nbTasks;
        nbTachesFictives = nbFictionalTasks;
        dureeMax = maxDuration;

        for (int i = 1; i <= nbNoeuds; i++) {
            PertNode node = new PertNode(i);
            noeuds.put(i, node);
            graphe.addVertex(node);
            arcsReels.put(i, new HashSet<>());
            arcsFictifs.put(i, new HashSet<>());
            nomsSuccReels.put(i, new ArrayList<>());
            nomsPredReels.put(i, new ArrayList<>());
        }
    }

    public void generatePertExercise() {
        reinitialiserGraphe();
        creerStructureDeBase();
        construireTablePrecedences();
        Map<PertNode, Integer> delta = calculerDatesAuPlusTot();
        construireCheminCritique(delta, calculerDatesAuPlusTard(delta));
    }

    /**
     * Construit d'abord un chemin couvrant tous les nœuds, puis ajoute les arcs restants.
     * Le chemin garantit la connexité ; le remplissage aléatoire garantit les quotas exacts.
     */
    private void creerStructureDeBase() {
        int reelsSurChemin = Math.min(nbTachesReelles, nbNoeuds - 1);
        List<Integer> positions = new ArrayList<>();
        for (int i = 1; i < nbNoeuds; i++) positions.add(i);
        Collections.shuffle(positions, alea);
        Set<Integer> positionsReelles = new HashSet<>(positions.subList(0, reelsSurChemin));

        for (int i = 1; i < nbNoeuds; i++) {
            boolean reel = positionsReelles.contains(i);
            ajouterArc(i, i + 1, reel ? dureeAleatoire() : 0, reel);
        }

        List<int[]> arcsDisponibles = new ArrayList<>();
        for (int src = 1; src < nbNoeuds; src++)
            for (int dst = src + 2; dst <= nbNoeuds; dst++)
                arcsDisponibles.add(new int[]{src, dst});
        Collections.shuffle(arcsDisponibles, alea);

        int reelsRestants = nbTachesReelles - reelsSurChemin;
        int fictifsRestants = nbTachesFictives - (nbNoeuds - 1 - reelsSurChemin);
        List<Boolean> types = new ArrayList<>();
        for (int i = 0; i < reelsRestants; i++) types.add(true);
        for (int i = 0; i < fictifsRestants; i++) types.add(false);
        Collections.shuffle(types, alea);

        for (int i = 0; i < types.size(); i++) {
            boolean reel = types.get(i);
            int[] arc = arcsDisponibles.get(i);
            ajouterArc(arc[0], arc[1], reel ? dureeAleatoire() : 0, reel);
        }
    }

    private boolean ajouterArc(int src, int dst, int duree, boolean reel) {
        if (src >= dst) throw new IllegalArgumentException("src doit être inférieur à dst");
        PertNode source = noeuds.get(src), destination = noeuds.get(dst);
        if (graphe.containsEdge(source, destination)) return false;

        String nom = nomTacheExcel(idxTache);
        if (!graphe.addEdge(source, destination, new PertEdge(nom, duree, false))) return false;
        idxTache++;

        if (reel) {
            arcsReels.get(src).add(dst);
            nomsSuccReels.get(src).add(nom);
            nomsPredReels.get(dst).add(nom);
        } else {
            arcsFictifs.get(src).add(dst);
        }
        return true;
    }

    /** Les précédences se propagent à travers toute chaîne de tâches fictives. */
    public void construireTablePrecedences() {
        tablePrecedences.clear();
        Map<Integer, Set<String>> precedentsParNoeud = new HashMap<>();

        for (int node = 1; node <= nbNoeuds; node++) {
            Set<String> precedents = new LinkedHashSet<>(nomsPredReels.get(node));
            for (int src = 1; src < node; src++)
                if (arcsFictifs.get(src).contains(node)) precedents.addAll(precedentsParNoeud.get(src));

            precedentsParNoeud.put(node, precedents);
            for (String task : nomsSuccReels.get(node))
                tablePrecedences.put(task, new LinkedHashSet<>(precedents));
        }
    }

    public SimpleDirectedGraph<PertNode, PertEdge> getGraph() {
        return graphe;
    }

    public Map<String, Set<String>> getPrecedences() {
        return tablePrecedences;
    }

    public Map<PertNode, Integer> calculerDatesAuPlusTot() {
        return calculerDates(null, false);
    }

    public Map<PertNode, Integer> calculerDatesAuPlusTard(Map<PertNode, Integer> delta) {
        return calculerDates(Objects.requireNonNull(delta), true);
    }

    private Map<PertNode, Integer> calculerDates(Map<PertNode, Integer> delta, boolean auPlusTard) {
        List<PertNode> ordre = new ArrayList<>(graphe.vertexSet());
        ordre.sort(Comparator.comparingInt(PertNode::getId));
        if (auPlusTard) Collections.reverse(ordre);

        int finProjet = auPlusTard ? delta.get(noeuds.get(nbNoeuds)) : 0;
        Map<PertNode, Integer> dates = new HashMap<>();
        for (PertNode node : ordre) dates.put(node, finProjet);

        for (PertNode source : ordre) {
            for (PertEdge edge : graphe.outgoingEdgesOf(source)) {
                PertNode destination = graphe.getEdgeTarget(edge);
                int date = auPlusTard
                        ? dates.get(destination) - edge.getDuration()
                        : dates.get(source) + edge.getDuration();
                PertNode cible = auPlusTard ? source : destination;
                dates.put(cible, auPlusTard
                        ? Math.min(dates.get(cible), date)
                        : Math.max(dates.get(cible), date));
            }
            if (auPlusTard) source.setEnd(dates.get(source));
            else source.setStart(dates.get(source));
        }
        return dates;
    }

    public List<PertEdge> construireCheminCritique(
            Map<PertNode, Integer> delta, Map<PertNode, Integer> phi) {
        Set<PertEdge> arcsCritiques = new HashSet<>();
        for (PertEdge edge : graphe.edgeSet()) {
            PertNode src = graphe.getEdgeSource(edge), dst = graphe.getEdgeTarget(edge);
            boolean critique = Objects.equals(delta.get(src), phi.get(src))
                    && Objects.equals(delta.get(dst), phi.get(dst))
                    && delta.get(dst) - delta.get(src) == edge.getDuration();
            edge.setCritical(critique);
            if (critique) arcsCritiques.add(edge);
        }

        List<PertEdge> chemin = new ArrayList<>();
        PertNode courant = noeuds.get(1), fin = noeuds.get(nbNoeuds);
        while (!courant.equals(fin)) {
            PertEdge suivant = null;
            for (PertEdge edge : graphe.outgoingEdgesOf(courant))
                if (arcsCritiques.contains(edge)) {
                    suivant = edge;
                    break;
                }
            if (suivant == null) return Collections.emptyList();
            chemin.add(suivant);
            courant = graphe.getEdgeTarget(suivant);
        }
        return chemin;
    }

    private void reinitialiserGraphe() {
        graphe.removeAllEdges(new HashSet<>(graphe.edgeSet()));
        for (int i = 1; i <= nbNoeuds; i++) {
            arcsReels.get(i).clear();
            arcsFictifs.get(i).clear();
            nomsSuccReels.get(i).clear();
            nomsPredReels.get(i).clear();
        }
        tablePrecedences.clear();
        idxTache = 0;
    }

    private int dureeAleatoire() {
        return 1 + alea.nextInt(dureeMax);
    }

    public static String nomTacheExcel(int indice) {
        if (indice < 0) throw new IllegalArgumentException("L'indice doit être positif");
        StringBuilder nom = new StringBuilder();
        do {
            nom.append((char) ('A' + indice % 26));
            indice = indice / 26 - 1;
        } while (indice >= 0);
        return nom.reverse().toString();
    }
}
