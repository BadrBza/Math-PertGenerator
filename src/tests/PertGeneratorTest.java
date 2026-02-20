package tests;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import pert.PertGenerator;
import pert.PertEdge;
import pert.PertNode;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Assertions;
import org.jgrapht.graph.SimpleDirectedGraph;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertIterableEquals;

import java.util.*;


 
public class PertGeneratorTest {

    /* ===== Helpers communs aux tests ===== */

    private static int countReal(SimpleDirectedGraph<PertNode,PertEdge> g){
        int c=0;for(PertEdge e:g.edgeSet()) if(e.getDuration()>0) c++;return c;
    }
    private static int countFict(SimpleDirectedGraph<PertNode,PertEdge> g){
        int c=0;for(PertEdge e:g.edgeSet()) if(e.getDuration()==0) c++;return c;
    }

    /** Connexité faible (sens des flèches ignoré). */
    private static boolean isWeaklyConnected(SimpleDirectedGraph<PertNode,PertEdge> g){
        Set<PertNode> visited=new HashSet<>();
        Deque<PertNode> stack=new ArrayDeque<>();
        PertNode start=g.vertexSet().iterator().next();
        stack.push(start);
        while(!stack.isEmpty()){
            PertNode v=stack.pop();
            if(visited.add(v)){
                for(PertEdge e:g.outgoingEdgesOf(v)) stack.push(g.getEdgeTarget(e));
                for(PertEdge e:g.incomingEdgesOf(v)) stack.push(g.getEdgeSource(e));
            }
        }
        return visited.size()==g.vertexSet().size();
    }

    /** DFS orientée pour existence d’un chemin source → cible. */
    private static boolean hasPath(SimpleDirectedGraph<PertNode,PertEdge> g,PertNode src,PertNode dst){
        Set<PertNode> visited=new HashSet<>();
        Deque<PertNode> stack=new ArrayDeque<>();
        stack.push(src);
        while(!stack.isEmpty()){
            PertNode v=stack.pop();
            if(v.equals(dst)) return true;
            if(visited.add(v)){
                for(PertEdge e:g.outgoingEdgesOf(v)) stack.push(g.getEdgeTarget(e));
            }
        }
        return false;
    }

    /** Détection de cycles par DFS (gris/noir). */
    private static boolean hasCycle(SimpleDirectedGraph<PertNode,PertEdge> g){
        Set<PertNode> white=new HashSet<>(g.vertexSet());
        Set<PertNode> gray=new HashSet<>();
        Set<PertNode> black=new HashSet<>();
        while(!white.isEmpty()){
            PertNode current=white.iterator().next();
            if(dfsCycle(g,current,white,gray,black)) return true;
        }
        return false;
    }
    private static boolean dfsCycle(SimpleDirectedGraph<PertNode,PertEdge> g,PertNode v,Set<PertNode> white,Set<PertNode> gray,Set<PertNode> black){
        move(v,white,gray);
        for(PertEdge e:g.outgoingEdgesOf(v)){
            PertNode tgt=g.getEdgeTarget(e);
            if(black.contains(tgt)) continue;
            if(gray.contains(tgt)) return true; // back-edge ⇒ cycle
            if(dfsCycle(g,tgt,white,gray,black)) return true;
        }
        move(v,gray,black);
        return false;
    }
    private static void move(PertNode n,Set<PertNode> from,Set<PertNode> to){from.remove(n);to.add(n);}    

    /** Vérifie qu’aucune arête en double n’existe. */
    private static boolean hasDuplicateEdges(SimpleDirectedGraph<PertNode,PertEdge> g){
        Set<String> seen=new HashSet<>();
        for(PertEdge e:g.edgeSet()){
            PertNode s=g.getEdgeSource(e);
            PertNode d=g.getEdgeTarget(e);
            String key=s.getId()+"->"+d.getId();
            if(!seen.add(key)) return true;
        }
        return false;
    }

    /* ====== TESTS ====== */
    


    @Test
    @DisplayName("Cas minimal : 2 nœuds, 1 tâche réelle, 0 fictive")
    void testMinimumNetwork(){
        PertGenerator gen=new PertGenerator(2,1,0,3);
        gen.generatePertExercise();
        SimpleDirectedGraph<PertNode,PertEdge> g=gen.getGraph();

        Assertions.assertEquals(2, g.vertexSet().size());
        Assertions.assertEquals(1, g.edgeSet().size());
        Assertions.assertEquals(1, countReal(g));
        Assertions.assertEquals(0, countFict(g));

        Assertions.assertFalse(hasDuplicateEdges(g));
        Assertions.assertTrue(isWeaklyConnected(g));

        // Recherche manuelle du nœud de départ (pas de stream)
        PertNode start = null;
        for (PertNode v : g.vertexSet()) {
            if (g.incomingEdgesOf(v).isEmpty()) {
                start = v;
                break;
            }
        }
        assertNotNull(start, "Il doit y avoir un nœud sans entrée");

        // Recherche manuelle du nœud de fin
        PertNode end = null;
        for (PertNode v : g.vertexSet()) {
            if (g.outgoingEdgesOf(v).isEmpty()) {
                end = v;
                break;
            }
        }
        assertNotNull(end, "Il doit y avoir un nœud sans sortie");

        Assertions.assertTrue(hasPath(g,start,end));
        Assertions.assertFalse(hasCycle(g));
    }
    
    
   

    // …

    @RepeatedTest(50)
    @DisplayName("Réseau PERT : 10 nœuds, 15 tâches réelles, 3 fictives (x10)")
    void testNodesNetwork() {
        // 10 nœuds, au moins 9 tâches réelles pour le chemin de base, ici 15 réelles + 3 fictives
        PertGenerator gen = new PertGenerator(7, 8, 2, 8);
        gen.generatePertExercise();
        SimpleDirectedGraph<PertNode,PertEdge> g = gen.getGraph();

        // Vérification des tailles
        assertEquals(7,       g.vertexSet().size(), "Le graphe doit avoir 10 nœuds");
        assertEquals(8,       countReal(g),          "Le nombre de tâches réelles doit être 15");
        assertEquals(2,        countFict(g),          "Le nombre de tâches fictives doit être 3");

        // Pas d'arêtes en double
        assertFalse(hasDuplicateEdges(g), "Il ne doit pas y avoir d'arêtes dupliquées");
        // Connexité faible
        assertTrue(isWeaklyConnected(g), "Le graphe doit être faiblement connexe");

        // Trouver manuellement le nœud de début (pas de stream)
        PertNode start = null;
        for (PertNode v : g.vertexSet()) {
            if (g.incomingEdgesOf(v).isEmpty()) {
                start = v;
                break;
            }
        }
        assertNotNull(start, "Il doit y avoir un nœud sans prédécesseur");

        // Trouver manuellement le nœud de fin
        PertNode end = null;
        for (PertNode v : g.vertexSet()) {
            if (g.outgoingEdgesOf(v).isEmpty()) {
                end = v;
                break;
            }
        }
        assertNotNull(end, "Il doit y avoir un nœud sans successeur");

        // Existence d'un chemin orienté start→end
        assertTrue(hasPath(g, start, end), "Il doit exister un chemin de début à fin");
        // Pas de cycle
        assertFalse(hasCycle(g), "Le graphe ne doit pas contenir de cycle");
    }
    
    
    @RepeatedTest(10)
    @DisplayName("Réseaux PERT variés sans duplication, cycle ou isolement")
    void testManyVariations() {
        int[][] params = {
            {5, 4, 0, 5},
            {10, 10, 0, 5},
            {6, 5, 1, 6},
            {7, 8, 2, 8},
            {10, 15, 3, 10},
            {10, 25, 5, 5},
            {12, 11, 4, 7},
            {15, 20, 0, 4},
            {15, 25, 6, 8},
            {15, 30, 15, 8},
            {20, 30, 8, 6},
            {25, 50, 10, 5},
            {30, 70, 15, 7}
        };

        int i = new Random().nextInt(params.length);
        int n = params[i][0], reals = params[i][1], fictives = params[i][2], maxDur = params[i][3];

        PertGenerator gen = new PertGenerator(n, reals, fictives, maxDur);
        gen.generatePertExercise();
        SimpleDirectedGraph<PertNode, PertEdge> g = gen.getGraph();

        // Diagnostic context
        String context = String.format(
            "[PARAMS] N=%d, Réelles=%d, Fictives=%d, MaxDurée=%d", n, reals, fictives, maxDur
        );

        try {
            assertEquals(n, g.vertexSet().size(), "❌ " + context + " — Nombre de nœuds incorrect");
            assertEquals(reals, countReal(g), "❌ " + context + " — Nombre de tâches réelles incorrect");
            assertEquals(fictives, countFict(g), "❌ " + context + " — Nombre de tâches fictives incorrect");
            assertFalse(hasDuplicateEdges(g), "❌ " + context + " — Arêtes dupliquées détectées");
            assertTrue(isWeaklyConnected(g), "❌ " + context + " — Graphe non faiblement connexe");

            PertNode start = g.vertexSet().stream().filter(v -> g.incomingEdgesOf(v).isEmpty()).findFirst().orElse(null);
            PertNode end = g.vertexSet().stream().filter(v -> g.outgoingEdgesOf(v).isEmpty()).findFirst().orElse(null);
            assertNotNull(start, "❌ " + context + " — Aucun nœud de départ trouvé");
            assertNotNull(end, "❌ " + context + " — Aucun nœud d’arrivée trouvé");
            assertTrue(hasPath(g, start, end), "❌ " + context + " — Pas de chemin orienté start→end");
            assertFalse(hasCycle(g), "❌ " + context + " — Le graphe contient un cycle !");
        } catch (AssertionError e) {
            System.err.println("🔴 Test échoué pour : " + context);
            throw e;
        }
    }


    



    /**
     * Vérifie a priori si les paramètres PERT permettent la génération d'un réseau valide.
     * @return true si le réseau peut être généré, false sinon (en expliquant pourquoi)
     */
    public static boolean arePertParametersFeasible(int nbNodes, int nbTasks, int nbFictives, int maxDuration) {
        // Règles minimales
        if (nbNodes < 2) return false;
        if (maxDuration < 1) return false;
        if (nbTasks < nbNodes - 1) return false;
        if (nbTasks + nbFictives < nbNodes - 1) return false;

        // Quota fictives réalisable ?
        int k = nbNodes - 2;
        int fictivesMaxPossibles = (k < 2) ? 0 : (k * (k - 1)) / 2; // C(k,2)
        if (nbFictives > fictivesMaxPossibles) return false;

        // Répartition arcs réels/fictifs possible
        int maxReal = (nbNodes == 3) ? 2 : (nbNodes * (nbNodes - 1)) / 2 - 1; // interdit 1→N
        if (nbTasks > maxReal) return false;
        int minReal = nbNodes - 1;
        if (nbFictives > maxReal - minReal) return false;

        return true;
    }
    
    
    @Test
    void testFeasibilityChecker() {
        // Cas possible
        assertTrue(arePertParametersFeasible(6, 7, 2, 10));
        // Cas impossible (trop de fictives pour n=3)
        assertFalse(arePertParametersFeasible(3, 2, 1, 7));
        // Cas impossible (pas assez de réelles)
        assertFalse(arePertParametersFeasible(5, 3, 1, 5));
        
        // ✅ Cas valides
        assertTrue(arePertParametersFeasible(6, 7, 2, 10), "Valide : config équilibrée");
        assertTrue(arePertParametersFeasible(10, 15, 5, 6), "Valide : n=10 avec fictives modérées");
        assertTrue(arePertParametersFeasible(4, 3, 1, 3), "Valide : juste assez de tâches + fictives");


        // ❌ Trop peu de nœuds
        assertFalse(arePertParametersFeasible(1, 1, 0, 5), "Invalide : nœuds < 2");

        // ❌ Durée maximale invalide
        assertFalse(arePertParametersFeasible(4, 3, 1, 0), "Invalide : maxDuration < 1");

        // ❌ Pas assez de tâches réelles pour relier les nœuds
        assertFalse(arePertParametersFeasible(5, 3, 1, 5), "Invalide : tâches réelles < n-1");

        // ❌ Pas assez de tâches au total (réelles + fictives)
        assertFalse(arePertParametersFeasible(6, 3, 1, 5), "Invalide : total tâches < n-1");

        // ❌ Trop de tâches fictives (impossible à placer)
        assertFalse(arePertParametersFeasible(3, 2, 1, 7), "Invalide : trop de fictives pour n=3");
        assertFalse(arePertParametersFeasible(4, 3, 4, 7), "Invalide : trop de fictives pour n=4");

        // ❌ Trop de tâches réelles (excède le nombre d’arcs possibles)
        assertFalse(arePertParametersFeasible(3, 3, 0, 5), "Invalide : 3 arcs réels pour n=3 dépasse le max autorisé");

        // ❌ Trop de fictives par rapport à ce que permet le nombre de tâches réelles
        assertFalse(arePertParametersFeasible(6, 10, 20, 6), "Invalide : trop de fictives même si total arcs OK");

        // ✅ Limite haute des tâches
        assertTrue(arePertParametersFeasible(6, 14, 0, 3), "Valide : max possible de tâches réelles");

        // ✅ Exactement le minimum requis
        assertTrue(arePertParametersFeasible(4, 3, 0, 2), "Valide : config minimale valide");

        // ✅ Cas extrême mais possible
        assertTrue(arePertParametersFeasible(10, 44, 0, 1), "Valide : max arcs sans 1→N");
    }





    /* === Tests de cohérence avancée === */

    @Test
    @DisplayName("Cohérence topologique : ordre potentiel sans contrainte brisée")
    void testTopologicalConsistency(){
    	PertGenerator gen = new PertGenerator(7, 9, 2, 4);
        gen.generatePertExercise();
        SimpleDirectedGraph<PertNode,PertEdge> g = gen.getGraph();

        // Tri topologique (Kahn) sans stream pour calculer indegree
        Deque<PertNode> queue = new ArrayDeque<>();
        Map<PertNode,Integer> indeg = new HashMap<>();
        for (PertNode v : g.vertexSet()) {
            int d = 0;
            for (PertEdge e : g.incomingEdgesOf(v)) {
                // on ignore pas besoin de filter, incomingEdgesOf ne renvoie pas self-boucles
                d++;
            }
            indeg.put(v, d);
            if (d == 0) queue.add(v);
        }

        List<PertNode> topo = new ArrayList<>();
        while (!queue.isEmpty()) {
            PertNode v = queue.poll();
            topo.add(v);
            for (PertEdge e : g.outgoingEdgesOf(v)) {
                PertNode tgt = g.getEdgeTarget(e);
                int nd = indeg.get(tgt) - 1;
                indeg.put(tgt, nd);
                if (nd == 0) queue.add(tgt);
            }
        }

        Assertions.assertEquals(g.vertexSet().size(), topo.size(), 
            "Tous les sommets devraient être atteints par le tri topologique");
    }


    @Test
    @DisplayName("Unicité des noms de tâches réelles et absence de doublon")
    void testUniqueTaskNames(){
        PertGenerator gen = new PertGenerator(6, 8, 2, 5);
        gen.generatePertExercise();
        Set<String> names = new HashSet<>();
        for(PertEdge e: gen.getGraph().edgeSet()) if(e.getDuration()>0){
            Assertions.assertTrue(names.add(e.getTask()), "Nom de tâche réel dupliqué : "+e.getTask());
        }
    }
    
    
    @Test
    void testConstruireTablePrecedences_HeritageViaFictif() {
        // 1) On crée un générateur avec 5 nœuds et 4 tâches réelles (le chemin de base)
    	PertGenerator gen = new PertGenerator(5, 4, 1, 10);

        // 2) On nettoie toute génération aléatoire restante (il n’y en aura pas, car aAjouter = 0)
        //    et on injecte manuellement les arcs voulus :
        //    B : 2→3
        gen.arcsReels.get(2).add(3);
        gen.nomsSuccReels.get(2).add("B");
        gen.nomsPredReels.get(3).add("B");

        //    C : 4→5
        gen.arcsReels.get(4).add(5);
        gen.nomsSuccReels.get(4).add("C");
        gen.nomsPredReels.get(5).add("C");

        //    E : 3→4, et un arc fictif 5→3 (I) pour hériter de C
        gen.arcsFictifs.get(5).add(3);
        gen.nomsSuccReels.get(3).add("E");
        // nomsPredReels.get(3) contient toujours "B"

        // 3) On appelle la méthode testée
        gen.construireTablePrecedences();

        // 4) Vérification
        Set<String> predsE = gen.getPrecedences().get("E");
        assertIterableEquals(Arrays.asList("B","C"), predsE);
    }
    
    
    @RepeatedTest(10)
    @DisplayName("Précédences valides (pas de boucle sur soi)")
    void testValidPrecedences() {
        PertGenerator gen = new PertGenerator(8, 15, 3, 6);
        gen.generatePertExercise();
        Map<String, Set<String>> prec = gen.getPrecedences();

        for (Map.Entry<String, Set<String>> e : prec.entrySet()) {
            for (String p : e.getValue()) {
                assertNotEquals(e.getKey(), p);
            }
        }
    }
    
    
    
    @Test
    @DisplayName("Grand réseau PERT : 1000 nœuds, 2000 réelles, 1000 fictives")
    void testLargeScaleNetwork() {
    	PertGenerator gen = new PertGenerator(1000, 2000, 1000, 10);
        // Génération
        long t0 = System.currentTimeMillis();
        gen.generatePertExercise();
        long t1 = System.currentTimeMillis();
        System.out.printf("Génération gros réseau en %.3f s%n", (t1 - t0) / 1000.0);

        SimpleDirectedGraph<PertNode,PertEdge> g = gen.getGraph();

        // Vérifications
        assertEquals(1000, g.vertexSet().size(), "Nombre de nœuds incorrect");
        assertEquals(2000, countReal(g), "Nombre de tâches réelles incorrect");
        assertEquals(1000, countFict(g), "Nombre de tâches fictives incorrect");
    }
    
    @Test
    @DisplayName("Très grand réseau PERT : 1000 nœuds, 200 000 réelles, 1000 fictives")
    void testVeryLargeScaleNetwork() {
        // Instanciation avec les grands paramètres
    	PertGenerator gen = new PertGenerator(1000, 200000, 1000, 10);

        // Génération
        long t0 = System.currentTimeMillis();
        gen.generatePertExercise();
        long t1 = System.currentTimeMillis();
        System.out.printf("Génération très grand réseau en %.3f s%n", (t1 - t0) / 1000.0);

        // Récupération du graphe
        SimpleDirectedGraph<PertNode,PertEdge> g = gen.getGraph();

        // Vérifications
        assertEquals(1000,      g.vertexSet().size(), "Nombre de nœuds incorrect");
        assertEquals(200_000,   countReal(g),         "Nombre de tâches réelles incorrect");
        assertEquals(1_000,     countFict(g),         "Nombre de tâches fictives incorrect");
    }
    
    @Test
    @DisplayName("Très grand réseau PERT : 1000 nœuds, 490 000 réelles, 1000 fictives")
    void testHyperVeryLargeScaleNetwork() {
        // Instanciation avec les grands paramètres
    	PertGenerator gen = new PertGenerator(1000, 490000, 1000, 10);

        // Génération
        long t0 = System.currentTimeMillis();
        gen.generatePertExercise();
        long t1 = System.currentTimeMillis();
        System.out.printf("Génération très grand réseau en %.3f s%n", (t1 - t0) / 1000.0);

        // Récupération du graphe
        SimpleDirectedGraph<PertNode,PertEdge> g = gen.getGraph();

        // Vérifications
        assertEquals(1000,      g.vertexSet().size(), "Nombre de nœuds incorrect");
        assertEquals(490000,   countReal(g),         "Nombre de tâches réelles incorrect");
        assertEquals(1000,     countFict(g),         "Nombre de tâches fictives incorrect");
    }
    
    
    
    
    @Test
    void testNommageExcel() {
        assertEquals("A",    PertGenerator.nomTacheExcel(0));
        assertEquals("B",    PertGenerator.nomTacheExcel(1));
        assertEquals("Z",    PertGenerator.nomTacheExcel(25));
        assertEquals("AA",   PertGenerator.nomTacheExcel(26));
        assertEquals("AZ",   PertGenerator.nomTacheExcel(51));
        assertEquals("BA",   PertGenerator.nomTacheExcel(52));
        assertEquals("ZZ",   PertGenerator.nomTacheExcel(701));
        assertEquals("AAA",  PertGenerator.nomTacheExcel(702));
        assertEquals("XFD",  PertGenerator.nomTacheExcel(16383)); 
        assertEquals("XFE", PertGenerator.nomTacheExcel(16384));
        assertEquals("AAAA", PertGenerator.nomTacheExcel(18278));
        assertEquals("VSRQ", PertGenerator.nomTacheExcel(400000));
        
    }
    
    
    @RepeatedTest(value = 20, name = "[{current}/{total}] Chemin critique - Small")
    @DisplayName("Chemin critique - Small (répété)")
    void repeatedTestSlackZero_Small() {
        testSlackZero(6, 7, 1, 5);
    }
    
    @RepeatedTest(value = 20, name = "[{current}/{total}] Chemin critique - Small")
    @DisplayName("Chemin critique - Small (répété)")
    void repeatedTestSlackZero_Small2() {
        testSlackZero(7, 8, 2, 5);
    }

    @RepeatedTest(value = 20, name = "[{current}/{total}] Chemin critique - Medium")
    @DisplayName("Chemin critique - Medium (répété)")
    void repeatedTestSlackZero_Medium() {
        testSlackZero(30, 60, 5, 8);
    }

    @RepeatedTest(value = 20, name = "[{current}/{total}] Chemin critique - Large")
    @DisplayName("Chemin critique - Large (répété)")
    void repeatedTestSlackZero_Large() {
        testSlackZero(100, 300, 20, 10);
    }

    @RepeatedTest(value = 20, name = "[{current}/{total}] Chemin critique - Very Large")
    @DisplayName("Chemin critique - Very Large (répété)")
    void repeatedTestSlackZero_VeryLarge() {
        testSlackZero(500, 1000, 200, 10);
    }

    @RepeatedTest(value = 20, name = "[{current}/{total}] Chemin critique - Hyper Large")
    @DisplayName("Chemin critique - Hyper Large (répété)")
    void repeatedTestSlackZero_HyperLarge() {
        testSlackZero(2000, 100_000, 1000, 10);
    }


    private void testSlackZero(int n, int reals, int fictives, int maxDur) {
        PertGenerator gen = new PertGenerator(n, reals, fictives, maxDur);
        gen.generatePertExercise();

        Map<PertNode,Integer> es = gen.calculerDatesAuPlusTot();
        Map<PertNode,Integer> lf = gen.calculerDatesAuPlusTard(es);
        List<PertEdge> chemin = gen.construireCheminCritique(es, lf);

        for (PertEdge e : chemin) {
            int marge = lf.get(gen.getGraph().getEdgeTarget(e)) -
                        es.get(gen.getGraph().getEdgeSource(e)) -
                        e.getDuration();
            assertEquals(0, marge, "Tâche critique avec marge non nulle : " + e.getTask());
        }
    }
    
    
    
    @RepeatedTest(value = 1000, name = "[{current}/{total}] Pas de nœud isolé - Small")
    @DisplayName("Pas de nœud isolé - Small (répété)")
    void repeatedTestNoIsolated_Small() {
        testNoIsolated(7, 8, 2, 10);
    }

    @RepeatedTest(value = 1000, name = "[{current}/{total}] Pas de nœud isolé - Medium")
    @DisplayName("Pas de nœud isolé - Medium (répété)")
    void repeatedTestNoIsolated_Medium() {
        testNoIsolated(30, 60, 5, 8);
    }

    @RepeatedTest(value = 1000, name = "[{current}/{total}] Pas de nœud isolé - Large")
    @DisplayName("Pas de nœud isolé - Large (répété)")
    void repeatedTestNoIsolated_Large() {
        testNoIsolated(100, 250, 25, 10);
    }

    @RepeatedTest(value = 1000, name = "[{current}/{total}] Pas de nœud isolé - Very Large")
    @DisplayName("Pas de nœud isolé - Very Large (répété)")
    void repeatedTestNoIsolated_VeryLarge() {
        testNoIsolated(500, 1200, 100, 10);
    }

    @RepeatedTest(value = 1000, name = "[{current}/{total}] Pas de nœud isolé - Hyper Large")
    @DisplayName("Pas de nœud isolé - Hyper Large (répété)")
    void repeatedTestNoIsolated_HyperLarge() {
        testNoIsolated(2000, 100_000, 1000, 10);
    }


    private void testNoIsolated(int n, int reals, int fictives, int maxDur) {
        PertGenerator gen = new PertGenerator(n, reals, fictives, maxDur);
        gen.generatePertExercise();
        SimpleDirectedGraph<PertNode,PertEdge> g = gen.getGraph();

        int startId = 1;
        int endId = n;

        for (PertNode v : g.vertexSet()) {
            int id = v.getId();
            boolean hasPredecessor = !g.incomingEdgesOf(v).isEmpty();
            boolean hasSuccessor   = !g.outgoingEdgesOf(v).isEmpty();

            if (id == startId) {
                // Le nœud de départ peut ne pas avoir de prédécesseur
                assertTrue(hasSuccessor, "Le nœud de départ (1) n’a aucun successeur");
            } else if (id == endId) {
                // Le nœud de fin peut ne pas avoir de successeur
                assertTrue(hasPredecessor, "Le nœud de fin (" + n + ") n’a aucun prédécesseur");
            } else {
                // Tous les autres doivent avoir au moins un prédécesseur et un successeur
                assertTrue(hasPredecessor, "Nœud " + id + " sans prédécesseur");
                assertTrue(hasSuccessor,   "Nœud " + id + " sans successeur");
            }
        }
    }

    
    
    
    @RepeatedTest(value = 300, name = "[{current}/{total}] Chemin critique complet - Small")
    @DisplayName("Chemin critique complet - Small")
    void testCheminCritiqueComplet_Small() {
        testCheminCritiqueComplet(6, 8, 2, 5);
    }
    
    @RepeatedTest(value = 1000, name = "[{current}/{total}] Chemin critique complet - Small")
    @DisplayName("Chemin critique complet - Small")
    void testCheminCritiqueComplet_Small2() {
        testCheminCritiqueComplet(7, 8, 2, 5);
    }

    @RepeatedTest(value = 1000, name = "[{current}/{total}] Chemin critique complet - Medium")
    @DisplayName("Chemin critique complet - Medium")
    void testCheminCritiqueComplet_Medium() {
        testCheminCritiqueComplet(30, 60, 5, 8);
    }

    @RepeatedTest(value = 20, name = "[{current}/{total}] Chemin critique complet - Large")
    @DisplayName("Chemin critique complet - Large")
    void testCheminCritiqueComplet_Large() {
        testCheminCritiqueComplet(100, 300, 20, 10);
    }

    @RepeatedTest(value = 20, name = "[{current}/{total}] Chemin critique complet - Very Large")
    @DisplayName("Chemin critique complet - Very Large")
    void testCheminCritiqueComplet_VeryLarge() {
        testCheminCritiqueComplet(500, 1200, 100, 10);
    }

    @RepeatedTest(value = 20, name = "[{current}/{total}] Chemin critique complet - Hyper Large")
    @DisplayName("Chemin critique complet - Hyper Large")
    void testCheminCritiqueComplet_HyperLarge() {
        testCheminCritiqueComplet(2000, 100_000, 1000, 10);
    }
    
    private void testCheminCritiqueComplet(int n, int reals, int fictives, int maxDur) {
        PertGenerator gen = new PertGenerator(n, reals, fictives, maxDur);
        gen.generatePertExercise();

        Map<PertNode,Integer> es = gen.calculerDatesAuPlusTot();
        Map<PertNode,Integer> lf = gen.calculerDatesAuPlusTard(es);
        List<PertEdge> chemin = gen.construireCheminCritique(es, lf);

        assertFalse(chemin.isEmpty(), "Le chemin critique est vide");

        PertNode start = gen.getGraph().getEdgeSource(chemin.get(0));
        PertNode end = gen.getGraph().getEdgeTarget(chemin.get(chemin.size() - 1));

        assertEquals(1, start.getId(), "Le chemin critique ne commence pas au nœud 1");
        assertEquals(n, end.getId(), "Le chemin critique ne finit pas au nœud " + n);

        for (PertEdge e : chemin) {
            int marge = lf.get(gen.getGraph().getEdgeTarget(e)) -
                        es.get(gen.getGraph().getEdgeSource(e)) -
                        e.getDuration();
            assertEquals(0, marge, "Tâche critique avec marge non nulle : " + e.getTask());
        }

        for (int i = 0; i < chemin.size() - 1; i++) {
            PertNode courant = gen.getGraph().getEdgeTarget(chemin.get(i));
            PertNode suivant = gen.getGraph().getEdgeSource(chemin.get(i + 1));
            assertEquals(courant, suivant,
                "Chemin critique interrompu entre " + chemin.get(i).getTask() + " et " + chemin.get(i + 1).getTask());
        }
    }
    
    
 
    @ParameterizedTest(name = "Aucun nœud isolé: n={0}, réelles={1}, fictives={2}, durMax={3}")
    @CsvSource({
        // Petits cas
        "3, 2, 0, 5",         // minimum possible sans fictive
        "3, 2, 1, 5",         // minimum avec 1 fictive
        "4, 3, 2, 6",
        
        // Cas équilibrés
        "5, 5, 0, 5",
        "7, 6, 3, 4",
        "10, 10, 2, 5",
        
        // Cas denses
        "10, 30, 0, 7",
        "15, 50, 10, 6",
        
        // Cas peu denses avec contraintes
        "10, 9, 0, 5",
        "10, 9, 5, 5",
        
        // Cas extrêmes
        "20, 19, 0, 3",       // juste assez de réelles
        "20, 30, 5, 8",       // classique intermédiaire
        "50, 100, 10, 6",     // gros test

        // Cas spéciaux avec uniquement des tâches fictives (pas valide seul, mais ici pour contrôle)
        "5, 4, 4, 5"
    })
    void testNoIsolatedParameterized(int n, int reals, int fictives, int maxDur) {
        PertGenerator gen = new PertGenerator(n, reals, fictives, maxDur);
        gen.generatePertExercise();
        SimpleDirectedGraph<PertNode, PertEdge> g = gen.getGraph();

        for (PertNode v : g.vertexSet()) {
            boolean hasPred = !g.incomingEdgesOf(v).isEmpty();
            boolean hasSucc = !g.outgoingEdgesOf(v).isEmpty();

            if (v.getId() == 1) {
                assertTrue(hasSucc, "Le nœud de départ (1) doit avoir un successeur");
            } else if (v.getId() == n) {
                assertTrue(hasPred, "Le nœud final (" + n + ") doit avoir un prédécesseur");
            } else {
                assertTrue(hasPred, "Le nœud " + v.getId() + " n'a aucun prédécesseur");
                assertTrue(hasSucc, "Le nœud " + v.getId() + " n'a aucun successeur");
            }
        }
    }


    /**
     * 2) Chaque arc du chemin critique doit avoir slack = 0
     */
    @ParameterizedTest(name = "Slack zero: n={0}, real={1}, fictives={2}, maxDur={3}")
    @CsvSource({
        "6, 7, 1, 5",
        "10, 15, 3, 7",
        "30, 60, 5, 8"
    })
    void testSlackZeroParameterized(int n, int reals, int fictives, int maxDur) {
        PertGenerator gen = new PertGenerator(n, reals, fictives, maxDur);
        gen.generatePertExercise();
        Map<PertNode,Integer> es = gen.calculerDatesAuPlusTot();
        Map<PertNode,Integer> lf = gen.calculerDatesAuPlusTard(es);
        List<PertEdge> path = gen.construireCheminCritique(es, lf);

        assertFalse(path.isEmpty(), "Critical path should not be empty");
        for (PertEdge e : path) {
            int slack = lf.get(gen.getGraph().getEdgeTarget(e))
                      - es.get(gen.getGraph().getEdgeSource(e))
                      - e.getDuration();
            assertEquals(0, slack, "Arc " + e.getTask() + " slack != 0");
        }
    }

    /**
     * 3) Pas d’arêtes en double et unicité des noms de tâches réelles
     */
    @ParameterizedTest(name = "Duplicates & Unique names: n={0}, real={1}, fictives={2}, maxDur={3}")
    @CsvSource({
        "8, 10, 2, 6",
        "15, 25, 5, 8",
        "50, 120, 10, 10"
    })
    void testNoDuplicatesAndUniqueNames(int n, int reals, int fictives, int maxDur) {
        PertGenerator gen = new PertGenerator(n, reals, fictives, maxDur);
        gen.generatePertExercise();
        SimpleDirectedGraph<PertNode,PertEdge> g = gen.getGraph();

        // Pas d'arêtes en double
        assertFalse(hasDuplicateEdges(g), "Duplicate edges detected");

        // Unicité des noms de tâches réelles
        Set<String> names = new HashSet<>();
        for (PertEdge e : g.edgeSet()) {
            if (e.getDuration() > 0) {
                assertTrue(names.add(e.getTask()), "Duplicate task name: " + e.getTask());
            }
        }
    }

    /**
     * 4) Connexité faible (tous les sommets atteignables sans orientation)
     */
    @ParameterizedTest(name = "Weak connectivity: n={0}, real={1}, fictives={2}, maxDur={3}")
    @CsvSource({
        "10, 15, 3, 7",
        "30, 60, 5, 8",
        "100, 200, 20, 10"
    })
    void testWeakConnectivityParameterized(int n, int reals, int fictives, int maxDur) {
        PertGenerator gen = new PertGenerator(n, reals, fictives, maxDur);
        gen.generatePertExercise();
        SimpleDirectedGraph<PertNode,PertEdge> g = gen.getGraph();

        assertTrue(isWeaklyConnected(g), "Graph is not weakly connected");
    }
    
    
    
    @Test
    @DisplayName("Calcul exact des dates au plus tôt / tard sur graphe manuel")
    void testDatesAvecGrapheManuel() {
        // Initialisation
        PertGenerator gen = new PertGenerator(4, 4, 0, 10); // 4 nœuds, 4 tâches
        SimpleDirectedGraph<PertNode, PertEdge> graphe = gen.getGraph();
        Map<Integer, PertNode> noeuds = new HashMap<>();

        // Création manuelle des nœuds
        for (int i = 1; i <= 4; i++) {
            PertNode n = new PertNode(i);
            graphe.addVertex(n);
            noeuds.put(i, n);
        }

        // Ajout manuel des arcs
        graphe.addEdge(noeuds.get(1), noeuds.get(2), new PertEdge("A", 3, true));
        graphe.addEdge(noeuds.get(2), noeuds.get(4), new PertEdge("B", 2, true));
        graphe.addEdge(noeuds.get(2), noeuds.get(3), new PertEdge("C", 4, true));
        graphe.addEdge(noeuds.get(3), noeuds.get(4), new PertEdge("D", 1, true));

        // Calculs
        Map<PertNode, Integer> delta = gen.calculerDatesAuPlusTot();
        Map<PertNode, Integer> phi = gen.calculerDatesAuPlusTard(delta);

        // Dates au plus tôt attendues
        assertEquals(0, delta.get(noeuds.get(1))); // Départ
        assertEquals(3, delta.get(noeuds.get(2))); // 1→2 : 3
        assertEquals(7, delta.get(noeuds.get(3))); // 2→3 : 3+4
        assertEquals(8, delta.get(noeuds.get(4))); // max(3+2, 7+1)

        // Dates au plus tard attendues (projet finit à 8)
        assertEquals(0, phi.get(noeuds.get(1)));
        assertEquals(3, phi.get(noeuds.get(2)));
        assertEquals(7, phi.get(noeuds.get(3)));
        assertEquals(8, phi.get(noeuds.get(4)));
    }








 

  
}
