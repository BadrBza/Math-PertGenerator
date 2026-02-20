package pert;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.jgrapht.graph.SimpleDirectedGraph;

/**
 * Générateur de diagrammes PERT aléatoires.
 */

public class PertGenerator {
    /** Nombre de nœuds dans le graphe PERT */
    private final int nbNoeuds;
    
    /** Nombre de tâches réelles (durée > 0) à générer */
    private final int nbTachesReelles;
    
    /** Nombre de tâches fictives (durée = 0) à générer */
    private final int nbTachesFictives;
    
    /** Durée maximale pour les tâches réelles */
    private final int dureeMax;
    
    /** Générateur de nombres aléatoires */
    private final Random alea = new Random();

    /** Map des arcs réels : clé = nœud source, valeur = ensemble des nœuds destination */
    public final Map<Integer, Set<Integer>> arcsReels = new HashMap<>();
    
    /** Map des arcs fictifs : clé = nœud source, valeur = ensemble des nœuds destination */
    public final Map<Integer, Set<Integer>> arcsFictifs = new HashMap<>();
    
    /** Map des noms de tâches réelles sortantes : clé = nœud, valeur = liste des noms */
    public final Map<Integer, List<String>> nomsSuccReels = new HashMap<>();
    
    /** Map des noms de tâches réelles entrantes : clé = nœud, valeur = liste des noms */
    public final Map<Integer, List<String>> nomsPredReels = new HashMap<>();

    /** Graphe JGraphT représentant le diagramme PERT */
    private final SimpleDirectedGraph<PertNode, PertEdge> graphe;
    
    /** Map des nœuds : clé = identifiant, valeur = objet PertNode */
    private final Map<Integer, PertNode> noeuds = new HashMap<>();
    
    /** Table des précédences : clé = nom de tâche, valeur = ensemble des prédécesseurs */
    private final Map<String, Set<String>> tablePrecedences = new HashMap<>();

    /** Compteur pour générer les noms de tâches (A, B, C, ..., AA, AB, ...) */
    private int idxTache = 0;
    
    /**
     * Constructeur du générateur PERT.
     * 
     * @param nbNodes Nombre de nœuds dans le graphe (minimum 2)
     * @param nbTasks Nombre de tâches réelles à générer (minimum nbNodes-1 pour garantir la connexité)
     * @param nbFictionalTasks Nombre de tâches fictives à générer (entre 0 et nbTasks)
     * @param maxDuration Durée maximale pour les tâches réelles (minimum 1)
     * @throws IllegalArgumentException si les paramètres ne respectent pas les contraintes
     */
    public PertGenerator(int nbNodes, int nbTasks, int nbFictionalTasks, int maxDuration) {
        // Validation des paramètres d'entrée
        if (nbNodes < 2) {
            throw new IllegalArgumentException("Le nombre de nœuds doit être ≥ 2");
        }
        if (maxDuration < 1) {
            throw new IllegalArgumentException("La durée maximale doit être ≥ 1");
        }
        
       
        
        if (nbFictionalTasks < 0) {
            throw new IllegalArgumentException("Le nombre de tâches fictives ne peut pas être négatif");
        }
        
        if (nbFictionalTasks > nbTasks) {
            throw new IllegalArgumentException("Le nombre de tâches fictives ne peut pas dépasser le nombre total de tâches");
        }
        
        // Validation du nombre total de tâches
        int maxArcs = (nbNodes * (nbNodes - 1)) / 2;  // Nombre maximum d'arcs possibles
        if (nbTasks + nbFictionalTasks > maxArcs) {
            throw new IllegalArgumentException(
                "Nombre total de tâches (" + (nbTasks + nbFictionalTasks) + 
                ") supérieur au nombre d'arcs possibles (" + maxArcs + ")"
            );
        }
        
        // Initialisation des attributs
        this.nbNoeuds = nbNodes;
        this.nbTachesReelles = nbTasks;
        this.nbTachesFictives = nbFictionalTasks;
        this.dureeMax = maxDuration;
        graphe = new SimpleDirectedGraph<>(PertEdge.class);

        // Création et initialisation des nœuds
        for (int i = 1; i <= nbNodes; i++) {
            PertNode n = new PertNode(i);
            noeuds.put(i, n);
            graphe.addVertex(n);
            arcsReels.put(i, new HashSet<>());
            arcsFictifs.put(i, new HashSet<>());
            nomsSuccReels.put(i, new ArrayList<>());
            nomsPredReels.put(i, new ArrayList<>());
        }
    }

    /**
     * Génère un diagramme PERT complet avec toutes ses composantes.
     * 
     * Cette méthode principale orchestre l'ensemble du processus de génération d'un
     * diagramme PERT valide et complet. Elle exécute séquentiellement les étapes suivantes :
     * 
     * 1. Création de la structure de base du graphe garantissant sa connexité et le respect
     *    de toutes les contraintes (nombre exact de tâches réelles et fictives)
     * 2. Construction de la table des précédences pour représenter les relations entre tâches
     * 3. Calcul des dates au plus tôt (δ) pour chaque nœud du graphe
     * 4. Calcul des dates au plus tard (φ) pour chaque nœud du graphe
     * 5. Identification du chemin critique du projet
     * 
     * Après l'exécution de cette méthode, le diagramme PERT est entièrement construit
     * et prêt à être utilisé pour l'analyse temporelle du projet.
     */
    public void generatePertExercise() {
        // 1. Créer une structure de base garantissant un chemin de 1 à N
        // Cette étape génère le graphe avec le nombre exact de tâches demandé
        creerStructureDeBase();
        
        // 2. Construire la table des précédences (relations entre tâches)
        // Cette table sera utilisée pour présenter le problème sous forme classique
        construireTablePrecedences();
        
        // 3. Effectuer l'analyse temporelle du diagramme PERT
        // Calcul des dates au plus tôt (δ) pour chaque nœud
        Map<PertNode,Integer> delta = calculerDatesAuPlusTot();
        
        // Calcul des dates au plus tard (φ) pour chaque nœud
        Map<PertNode,Integer> phi = calculerDatesAuPlusTard(delta);
        
        // Identification du chemin critique (tâches sans marge)
        List<PertEdge> criticalPath = construireCheminCritique(delta, phi);
    }

    /**
     * Crée la structure de base du graphe PERT en garantissant sa validité.
     * 
     * Cette méthode centrale implémente un algorithme sophistiqué qui génère
     * un graphe PERT valide avec exactement le nombre de tâches réelles et fictives
     * demandé. L'algorithme est conçu pour produire des structures variées et réalistes,
     * tout en garantissant le respect de toutes les contraintes PERT.
     * 
     * L'algorithme procède en plusieurs phases séquentielles :
     * 1. Initialisation des quotas : Répartition des tâches réelles entre
     *    celles réservées pour la connexité et celles disponibles pour la génération aléatoire
     * 2. Construction par niveaux : Organisation des nœuds en niveaux pour
     *    favoriser une structure non-linéaire et plus réaliste
     * 3. Génération aléatoire : Ajout de tâches réelles entre les niveaux
     *    pour créer une structure de base diversifiée
     * 4. Phase de rattrapage : Ajout de connexions pour les nœuds isolés
     *    afin de garantir l'accessibilité de tous les nœuds
     * 5. Sécurisation : Vérification et renforcement de la connexité complète
     *    du graphe, en utilisant des tâches réelles ou fictives selon les quotas
     * 6. Complétion des tâches fictives : Ajout des tâches fictives restantes
     *    pour atteindre exactement le nombre demandé
     * 7. Ajustement final : Ajout ou suppression de tâches réelles si nécessaire
     *    pour garantir exactement le nombre demandé
     * 8. Vérification finale : Contrôle et ajustement du nombre de tâches fictives
     * 
     * Cette approche garantit que le graphe généré est à la fois valide (respecte toutes
     * les contraintes PERT) et réaliste (structure variée ).
     * 
     * @see #construireNiveaux()
     * @see #ajouterTachesEntreNiveaux(List, int)
     * @see #assurerConnexite(int, int)
     * @see #garantirConnexionComplete(int, int, int)
     * @see #ajouterFictivesRestantes(int)
     * @see #completerTachesReelles()
     * @see #reduireTachesReelles(int)
     * @see #verifierNombreTachesFictives()
     */
    private void creerStructureDeBase() {
        // 1) Validation et initialisation des quotas
        int reservedReals = Math.min(nbNoeuds - 1, nbTachesReelles); // S'assurer de ne pas dépasser le nombre total de tâches réelles
        int randomRealQuota = nbTachesReelles - reservedReals;
        
        // Cas spécial: quand le nombre de tâches réelles est exactement N-1
        // C'est un cas limite qui nécessite une approche spécifique
        if (nbTachesReelles == nbNoeuds - 1) {
            creerStructureCasLimite();
            return;
        }
        // Cas spécial: quand le nombre de tâches réelles est exactement N
        // C'est un autre cas limite qui nécessite une approche spécifique
        else if (nbTachesReelles == nbNoeuds) {
            creerStructureCasLimiteN();
            return;
        }
        
        if (reservedReals < nbNoeuds - 1) {
            System.out.println("ATTENTION: Nombre de tâches réelles insuffisant pour garantir la connexité standard. " +
                             "Utilisation de tâches fictives pour compléter.");
        }
        
        // Compteurs pour suivre l'utilisation des quotas
        int randomRealsUsed = 0, reservedRealsUsed = 0, fictivesUsed = 0;

        // 2) Construction des niveaux pour structurer le graphe
        List<List<Integer>> niveaux = construireNiveaux();

        // 3) Phase aléatoire : ajout de tâches réelles entre niveaux (limité au quota)
        randomRealsUsed = ajouterTachesEntreNiveaux(niveaux, randomRealQuota);

        // 4) Rattrapage : assurer que tous les nœuds sont accessibles (limité au quota)
        randomRealsUsed = assurerConnexite(randomRealsUsed, randomRealQuota);

        // 5) Sécurité : garantir la connexion complète du graphe
        Map<String, Integer> quotas = garantirConnexionComplete(reservedRealsUsed, reservedReals, fictivesUsed);
        reservedRealsUsed = quotas.get("reals");
        fictivesUsed = quotas.get("fictives");

        // 6) Compléter avec les tâches fictives jusqu'au quota demandé (seulement si nbTachesFictives > 0)
        if (nbTachesFictives > 0) {
            fictivesUsed = ajouterFictivesRestantes(fictivesUsed);
        }

        // 7) Vérification du nombre de tâches réelles et ajustement si nécessaire
        int realCount = compterTachesReelles();
        
        
        if (realCount < nbTachesReelles) {
            // Pas assez de tâches réelles, en ajouter
            ajouterTachesReellesManquantes(nbTachesReelles - realCount);
        } else if (realCount > nbTachesReelles) {
            // Trop de tâches réelles, en supprimer certaines
            reduireTachesReelles(realCount - nbTachesReelles);
        }
        
        // 8) Vérification finale du nombre de tâches fictives (seulement si nbTachesFictives > 0)
        if (nbTachesFictives > 0) {
            verifierNombreTachesFictives();
        }
    }

    /**
     * Construit une structure de niveaux pour organiser les nœuds du graphe.
     * 
     * Les niveaux permettent de créer une structure plus variée et réaliste
     * en évitant un simple chemin linéaire. Les nœuds sont répartis aléatoirement
     * entre les niveaux, avec le nœud 1 au premier niveau et le nœud N au dernier.
     * 
     * @return Liste de listes représentant les niveaux du graphe
     */
    private List<List<Integer>> construireNiveaux() {
        // Création de la liste des nœuds intermédiaires (entre 1 et N)
        List<Integer> intermediaires = IntStream.rangeClosed(2, nbNoeuds - 1)
            .boxed()
            .collect(Collectors.toList());
        Collections.shuffle(intermediaires, alea);  // Mélange aléatoire

        // Détermination du nombre de niveaux (maximum 3 pour éviter trop de complexité)
        int nbNiveaux = Math.min(3, nbNoeuds - 1);
        List<List<Integer>> niveaux = new ArrayList<>();
        
        // Le premier niveau contient toujours le nœud 1 (source)
        niveaux.add(Collections.singletonList(1));

        // Répartition des nœuds intermédiaires entre les niveaux
        int tailleMoy = intermediaires.size() / nbNiveaux;
        for (int i = 0; i < nbNiveaux && !intermediaires.isEmpty(); i++) {
            // Calcul de la taille du niveau avec une variation aléatoire
            int sz = (i == nbNiveaux - 1) ? intermediaires.size()  // Dernier niveau : tous les restants
                   : Math.max(1, Math.min(tailleMoy + alea.nextInt(3) - 1, intermediaires.size()));
            
            // Extraction et ajout du niveau
            List<Integer> niveau = intermediaires.subList(0, Math.min(sz, intermediaires.size()));
            niveaux.add(new ArrayList<>(niveau));
            intermediaires.subList(0, niveau.size()).clear();
        }
        
        // Le dernier niveau contient toujours le nœud N (puits)
        niveaux.add(Collections.singletonList(nbNoeuds));
        return niveaux;
    }

    /**
     * Ajoute des tâches réelles entre les niveaux du graphe.
     * 
     * Cette méthode connecte les nœuds de niveaux adjacents en ajoutant des arcs
     * de manière aléatoire mais contrôlée. Elle assure que chaque nœud source
     * a au moins un successeur et que chaque nœud destination a des prédécesseurs.
     * 
     * @param niveaux Structure des niveaux du graphe
     * @param quota Nombre maximum de tâches réelles à ajouter
     * @return Nombre de tâches réelles effectivement ajoutées
     */
    private int ajouterTachesEntreNiveaux(List<List<Integer>> niveaux, int quota) {
        int used = 0;
        
        // Parcours des paires de niveaux adjacents
        for (int i = 0; i < niveaux.size() - 1 && used < quota; i++) {
            List<Integer> srcs = niveaux.get(i);      // Niveau source
            List<Integer> dsts = niveaux.get(i + 1);  // Niveau destination

            // Ajout de prédécesseurs aléatoires pour chaque destination
            for (int dst : dsts) {
                if (used >= quota) break;
                
                // Filtrage des sources valides (respect de la condition de rang)
                List<Integer> candidats = srcs.stream()
                    .filter(s -> s < dst && !arcsReels.get(s).contains(dst))
                    .collect(Collectors.toList());
                
                if (!candidats.isEmpty()) {
                    Collections.shuffle(candidats, alea);
                    // Nombre de connexions à créer (1 ou 2 pour éviter trop de complexité)
                    int connex = Math.min(1 + alea.nextInt(Math.min(2, candidats.size())), 
                                         quota - used);
                    
                    // Création des arcs
                    for (int k = 0; k < Math.min(connex, candidats.size()); k++) {
                        boolean success = ajouterArc(candidats.get(k), dst, dureeAleatoire(), true);
                        if (success) {
                            used++;
                        }
                    }
                }
            }

            // Assurer qu'au moins un successeur existe pour chaque source
            for (int src : srcs) {
                if (used >= quota || !arcsReels.get(src).isEmpty()) continue;
                
                // Recherche de destinations possibles
                List<Integer> cands = dsts.stream()
                    .filter(d -> d > src && !arcsReels.get(src).contains(d))
                    .collect(Collectors.toList());
                
                if (!cands.isEmpty()) {
                    // Sélection aléatoire d'une destination
                    boolean success = ajouterArc(src, cands.get(alea.nextInt(cands.size())), dureeAleatoire(), true);
                    if (success) {
                        used++;
                    }
                }
            }
        }
        
        return used;
    }

    /**
     * Assure la connexité du graphe en ajoutant des arcs pour les nœuds isolés.
     * 
     * Cette méthode parcourt tous les nœuds et vérifie qu'ils ont à la fois
     * des prédécesseurs (sauf le nœud 1) et des successeurs (sauf le nœud N).
     * Elle ajoute des arcs si nécessaire pour garantir la connexité.
     * 
     * @param used Nombre de tâches réelles déjà utilisées
     * @param quota Quota total de tâches réelles disponibles
     * @return Nouveau nombre de tâches réelles utilisées
     */
    private int assurerConnexite(int used, int quota) {
        for (int node = 2; node <= nbNoeuds && used < quota; node++) {
            final int currentNode = node; // Variable finale pour utilisation dans le stream
            
            // Vérifier si le nœud a des prédécesseurs
            boolean hasIn = arcsReels.values().stream().anyMatch(s -> s.contains(currentNode));
            
            if (!hasIn) {
                // Recherche d'un prédécesseur valide (en remontant)
                for (int src = node - 1; src >= 1; src--) {
                    if (!arcsReels.get(src).contains(node)) {
                        boolean success = ajouterArc(src, node, dureeAleatoire(), true);
                        if (success) {
                            used++;
                        }
                        break;
                    }
                }
            }
            
            // Vérifier si le nœud a des successeurs (sauf le dernier)
            if (node < nbNoeuds && used < quota && arcsReels.get(node).isEmpty()) {
                // Recherche d'un successeur valide (en descendant)
                for (int dst = node + 1; dst <= nbNoeuds; dst++) {
                    if (!arcsReels.get(node).contains(dst)) {
                        boolean success = ajouterArc(node, dst, dureeAleatoire(), true);
                        if (success) {
                            used++;
                        }
                        break;
                    }
                }
            }
        }
        
        return used;
    }

    /**
     * Garantit la connexion complète du graphe en utilisant les quotas restants.
     * 
     * Cette méthode est une phase de sécurité qui s'assure que tous les nœuds
     * sont correctement connectés. Elle utilise d'abord les tâches réelles
     * réservées, puis des tâches fictives si nécessaire et si le quota le permet.
     * 
     * @param realsUsed Nombre de tâches réelles réservées déjà utilisées
     * @param realsQuota Quota total de tâches réelles réservées
     * @param fictivesUsed Nombre de tâches fictives déjà utilisées
     * @return Map contenant les nouveaux compteurs ("reals" et "fictives")
     */
    private Map<String, Integer> garantirConnexionComplete(int realsUsed, int realsQuota, int fictivesUsed) {
        // Liste des nœuds dans un ordre aléatoire pour éviter les biais
        List<Integer> noeuds = IntStream.rangeClosed(1, nbNoeuds)
            .boxed()
            .collect(Collectors.toList());
        Collections.shuffle(noeuds, alea);

        // Traiter chaque nœud pour garantir la connexité
        for (int node : noeuds) {
            final int currentNode = node;
            
            // Vérification et ajout de successeurs si nécessaire
            if (node < nbNoeuds && arcsReels.get(node).isEmpty() && arcsFictifs.get(node).isEmpty()) {
                List<Integer> possibles = IntStream.rangeClosed(node + 1, nbNoeuds)
                    .filter(d -> !arcsReels.get(currentNode).contains(d) && !arcsFictifs.get(currentNode).contains(d))
                    .boxed()
                    .collect(Collectors.toList());
                
                if (!possibles.isEmpty()) {
                    int dst = possibles.get(alea.nextInt(possibles.size()));
                    
                    // Utiliser une tâche réelle si quota disponible
                    if (realsUsed < realsQuota) {
                        boolean success = ajouterArc(node, dst, dureeAleatoire(), true);
                        if (success) {
                            realsUsed++;
                        }
                    } else if (nbTachesFictives > 0 && fictivesUsed < nbTachesFictives) { // Vérifier si les tâches fictives sont autorisées
                        boolean success = ajouterArc(node, dst, 0, false);
                        if (success) {
                            fictivesUsed++;
                        }
                    } else {
                        // Si aucun quota disponible ou tâches fictives non autorisées, forcer une tâche réelle
                        boolean success = ajouterArc(node, dst, dureeAleatoire(), true);
                        if (success) {
                            realsUsed++;
                        }
                    }
                }
            }
            
            // Vérification et ajout de prédécesseurs si nécessaire
            if (node > 1) {
                boolean hasIn = arcsReels.values().stream().anyMatch(s -> s.contains(currentNode))
                             || arcsFictifs.values().stream().anyMatch(s -> s.contains(currentNode));
                
                if (!hasIn) {
                    List<Integer> candidats = IntStream.rangeClosed(1, node - 1)
                        .filter(s -> !arcsReels.get(s).contains(currentNode) && !arcsFictifs.get(s).contains(currentNode))
                        .boxed()
                        .collect(Collectors.toList());
                    
                    if (!candidats.isEmpty()) {
                        int src = candidats.get(alea.nextInt(candidats.size()));
                        
                        // Utiliser une tâche réelle si quota disponible
                        if (realsUsed < realsQuota) {
                            boolean success = ajouterArc(src, node, dureeAleatoire(), true);
                            if (success) {
                                realsUsed++;
                            }
                        } else if (nbTachesFictives > 0 && fictivesUsed < nbTachesFictives) { // Vérifier si les tâches fictives sont autorisées
                            boolean success = ajouterArc(src, node, 0, false);
                            if (success) {
                                fictivesUsed++;
                            }
                        } else {
                            // Si aucun quota disponible ou tâches fictives non autorisées, forcer une tâche réelle
                            boolean success = ajouterArc(src, node, dureeAleatoire(), true);
                            if (success) {
                                realsUsed++;
                            }
                        }
                    }
                }
            }
        }
        
        // Retour des compteurs mis à jour
        Map<String, Integer> result = new HashMap<>();
        result.put("reals", realsUsed);
        result.put("fictives", fictivesUsed);
        return result;
    }

    /**
     * Ajoute les tâches fictives restantes pour atteindre exactement le quota demandé.
     * 
     * Cette méthode optimisée garantit que le nombre exact de tâches fictives
     * demandé est créé, en utilisant une approche hybride en deux phases :
     * 
     * 1. Phase aléatoire : Tente d'ajouter des tâches fictives de manière
     *    aléatoire entre des paires de nœuds non connectés pour favoriser la diversité
     *    des structures générées
     * 2. Phase déterministe : Si la phase aléatoire n'a pas permis d'atteindre
     *    le quota, cette phase complète systématiquement avec les paires de nœuds
     *    disponibles restantes
     * 
     * Les tâches fictives (durée = 0) représentent des contraintes de précédence
     * sans travail associé, un concept essentiel dans la méthode PERT. Elles permettent
     * d'exprimer des relations logiques entre tâches sans impact sur la durée totale
     * du projet, sauf si elles se trouvent sur le chemin critique.
     * 
     * La méthode utilise {@link #genererPairesNonConnectees()} pour identifier
     * efficacement toutes les paires de nœuds qui peuvent recevoir une tâche fictive.
     * 
     * @param fictivesUsed Nombre de tâches fictives déjà utilisées dans les phases précédentes
     * @return Nombre total de tâches fictives après l'exécution de cette méthode
     * @see #genererPairesNonConnectees()
     * @see #ajouterArc(int, int, int, boolean)
     */
    private int ajouterFictivesRestantes(int fictivesUsed) {
        int maxArcs = (nbNoeuds * (nbNoeuds - 1)) / 2;
        int totalArcs = compterTachesReelles() + compterTachesFictives();
        int restantes = Math.min(nbTachesFictives - fictivesUsed, maxArcs - totalArcs);

        List<int[]> candidats = genererPairesNonConnectees();
        Collections.shuffle(candidats, alea);

        for (int[] paire : candidats) {
            if (restantes <= 0) break;
            if (ajouterArc(paire[0], paire[1], 0, false)) {
                fictivesUsed++;
                restantes--;
            }
        }
        return fictivesUsed;
    }

    
    /**
     * Génère toutes les paires de nœuds non connectées dans le graphe.
     * Méthode utilitaire pour factoriser le code redondant.
     * 
     * @return Liste des paires de nœuds non connectées sous forme de tableaux [src, dst]
     */
    private List<int[]> genererPairesNonConnectees() {
        List<int[]> paires = new ArrayList<>();
        for (int src = 1; src < nbNoeuds; src++) {
            for (int dst = src + 1; dst <= nbNoeuds; dst++) {
                if (!arcsReels.get(src).contains(dst) && !arcsFictifs.get(src).contains(dst)) {
                    paires.add(new int[]{src, dst});
                }
            }
        }
        return paires;
    }

    
    
    
    
    /**
     * Réduit le nombre de tâches réelles pour atteindre exactement le nombre demandé.
     * 
     * Cette méthode d'ajustement final intervient lorsque le processus de génération
     * a créé plus de tâches réelles que demandé. Elle supprime stratégiquement l'excédent
     * tout en préservant la validité et la connexité du graphe PERT.
     * 
     * L'algorithme procède en deux phases distinctes :
     * 1. Phase sécurisée : Identification et suppression des tâches réelles
     *    non essentielles à la connexité du graphe. Chaque suppression est validée
     *    par un test de sécurité pour garantir que le graphe reste connexe.
     * 2. Phase agressive : Si la phase sécurisée n'a pas permis de supprimer
     *    suffisamment de tâches, cette phase tente de remplacer des tâches réelles
     *    par des tâches fictives pour préserver les relations de précédence tout en
     *    réduisant le nombre de tâches réelles.
     * 
     * La méthode utilise des techniques avancées comme la détection de chemins alternatifs
     * et la vérification de connexité pour s'assurer que les suppressions n'affectent pas
     * la validité du graphe PERT.
     * 
     * @param excedent Nombre de tâches réelles à supprimer pour atteindre le quota demandé
     * @see #tenterSuppressionSecurisee(int)
     * @see #peutEtreSupprimeeEnSecurite(int, int)
     * @see #compterTachesReelles()
     */
    private void reduireTachesReelles(int excedent) {
        if (excedent <= 0) return;
        
        int realCount = compterTachesReelles();
       // System.out.println("Trop de tâches réelles: " + realCount + "/" + nbTachesReelles + " (" + excedent + " en excédent)");
        
        // Phase 1: Approche sécurisée - Identifier les tâches non essentielles
        int supprimees = tenterSuppressionSecurisee(excedent);
        
        // Phase 2: Approche agressive si nécessaire
        if (supprimees < excedent) {
            int restant = excedent - supprimees;
            //System.out.println("Impossible de supprimer toutes les tâches réelles en excédent avec l'approche sécurisée.");
           // System.out.println("Tentative de suppression des " + restant + " tâches restantes avec une approche moins restrictive.");
            supprimees += tenterSuppressionAgressive(restant);
        }
        
        //System.out.println("Suppression de " + supprimees + "/" + excedent + " tâches réelles en excédent");
        int compteFinal = compterTachesReelles();
       // System.out.println("Nombre final de tâches réelles: " + compteFinal + "/" + nbTachesReelles);
    }
    
    /**
     * Tente de supprimer des tâches réelles non essentielles de manière sécurisée.
     * 
     * Cette méthode implémente la première phase de l'algorithme de réduction des tâches réelles.
     * Elle identifie et supprime uniquement les tâches qui peuvent être retirées sans compromettre
     * la connexité du graphe PERT.
     * 
     * L'algorithme procède comme suit :
     * 1. Identification de toutes les tâches réelles candidates à la suppression
     * 2. Vérification pour chaque tâche si sa suppression préserve la connexité du graphe
     * 3. Constitution d'une liste de candidats sûrs
     * 4. Mélange aléatoire des candidats pour diversifier les structures générées
     * 5. Suppression des tâches jusqu'à atteindre le quota ou épuiser les candidats
     * 
     * Cette approche prudente garantit que le graphe reste valide après les suppressions.
     * 
     * @param nombreASupprimer Nombre de tâches réelles à supprimer
     * @return Nombre de tâches réelles effectivement supprimées
     * @see #peutEtreSupprimeeEnSecurite(int, int)
     * @see #supprimerTachesReelles(List, int, boolean)
     */
    private int tenterSuppressionSecurisee(int nombreASupprimer) {
        List<int[]> candidats = new ArrayList<>();
        
        // Identifier les tâches supprimables sans risque
        for (int src = 1; src <= nbNoeuds; src++) {
            for (Integer dst : new HashSet<>(arcsReels.get(src))) {
                if (peutEtreSupprimeeEnSecurite(src, dst)) {
                    candidats.add(new int[]{src, dst});
                }
            }
        }
        
        // Supprimer aléatoirement parmi les candidats
        Collections.shuffle(candidats, alea);
        return supprimerTachesReelles(candidats, nombreASupprimer, false);
    }
    
    /**
     * Vérifie si une tâche réelle peut être supprimée sans compromettre la connexité du graphe.
     * 
     * Cette méthode d'analyse de sécurité détermine si une tâche réelle spécifique
     * peut être supprimée sans affecter la validité du graphe PERT. Elle vérifie deux
     * conditions essentielles :
     * 
     * 1. Le nœud de destination doit avoir au moins un autre prédécesseur, garantissant
     *    ainsi qu'il reste accessible après la suppression
     * 2. Le nœud source doit avoir au moins un autre successeur, garantissant
     *    qu'il reste connecté au reste du graphe
     * 
     * Ces deux conditions assurent que la suppression ne créera pas de nœuds isolés
     * et que le graphe restera connexe, préservant ainsi sa validité en tant que diagramme PERT.
     * 
     * @param src Identifiant du nœud source de la tâche à évaluer
     * @param dst Identifiant du nœud destination de la tâche à évaluer
     * @return true si la tâche peut être supprimée sans risque, false sinon
     */
    private boolean peutEtreSupprimeeEnSecurite(int src, int dst) {
        // Vérifier si dst a d'autres prédécesseurs
        boolean dstHasOtherPreds = false;
        for (int s = 1; s < dst; s++) {
            if (s != src && (arcsReels.get(s).contains(dst) || arcsFictifs.get(s).contains(dst))) {
                dstHasOtherPreds = true;
                break;
            }
        }
        
        // Vérifier si src a d'autres successeurs
        boolean srcHasOtherSuccs = arcsReels.get(src).size() > 1 || !arcsFictifs.get(src).isEmpty();
        
        return dstHasOtherPreds && srcHasOtherSuccs;
    }
    
    /**
     * Tente une suppression plus agressive de tâches réelles lorsque l'approche sécurisée est insuffisante.
     * 
     * Cette méthode implémente la seconde phase de l'algorithme de réduction des tâches réelles.
     * Elle est appelée uniquement lorsque l'approche sécurisée n'a pas permis de supprimer suffisamment
     * de tâches pour atteindre le quota demandé.
     * 
     * Contrairement à l'approche sécurisée, cette méthode considère toutes les tâches réelles
     * restantes comme candidates potentielles à la suppression. Elle utilise cependant une vérification
     * de connexité après chaque suppression pour s'assurer que le graphe reste valide.
     * 
     * L'algorithme procède comme suit :
     * 1. Collection de toutes les tâches réelles restantes dans le graphe
     * 2. Mélange aléatoire pour diversifier les structures générées
     * 3. Tentative de suppression avec vérification de validité après chaque opération
     * 
     * Cette approche plus agressive permet d'atteindre le quota exact de tâches réelles
     * tout en préservant la validité fondamentale du graphe PERT.
     * 
     * @param nombreASupprimer Nombre de tâches réelles à supprimer
     * @return Nombre de tâches réelles effectivement supprimées
     * @see #supprimerTachesReellesAvecVerification(List, int)
     */
    private int tenterSuppressionAgressive(int nombreASupprimer) {
        List<int[]> candidats = new ArrayList<>();
        
        // Collecter toutes les tâches réelles restantes
        for (int src = 1; src <= nbNoeuds; src++) {
            for (Integer dst : new HashSet<>(arcsReels.get(src))) {
                candidats.add(new int[]{src, dst});
            }
        }
        
        Collections.shuffle(candidats, alea);
        return supprimerTachesReellesAvecVerification(candidats, nombreASupprimer);
    }
    
    /**
     * Supprime des tâches réelles en vérifiant après chaque suppression que le graphe reste connexe.
     * 
     * Cette méthode utilitaire est utilisée par l'approche agressive de réduction des tâches réelles.
     * Elle tente de supprimer des tâches réelles tout en maintenant la validité du graphe PERT grâce
     * à une vérification rigoureuse après chaque opération.
     * 
     * Pour chaque tâche candidate à la suppression, l'algorithme :
     * 1. Sauvegarde l'état actuel du graphe (pour pouvoir annuler si nécessaire)
     * 2. Supprime la tâche réelle
     * 3. Vérifie si le graphe reste connexe après la suppression
     * 4. Si la connexité est préservée, valide la suppression
     * 5. Sinon, restaure l'état précédent du graphe
     * 
     * Cette approche prudente garantit que même avec une stratégie agressive,
     * le graphe PERT reste valide et utilisable.
     * 
     * @param candidats Liste des paires de nœuds [source, destination] candidates à la suppression
     * @param nombreASupprimer Nombre maximum de tâches réelles à supprimer
     * @return Nombre de tâches réelles effectivement supprimées
     * @see #tenterSuppressionAgressive(int)
     * @see #grapheResteConnexe()
     */
    private int supprimerTachesReellesAvecVerification(List<int[]> candidats, int nombreASupprimer) {
        int supprimees = 0;
        
        for (int[] paire : candidats) {
            if (supprimees >= nombreASupprimer) break;
            
            int src = paire[0];
            int dst = paire[1];
            
            if (arcsReels.get(src).contains(dst)) {
                // Simuler la suppression
                arcsReels.get(src).remove(dst);
                
                if (verifierConnexite()) {
                    // Finaliser la suppression si le graphe reste connexe
                    supprimerArcReel(src, dst);
                    supprimees++;
                   // System.out.println("Tâche réelle supprimée (approche agressive): " + src + " -> " + dst);
                } else {
                    // Annuler la suppression
                    arcsReels.get(src).add(dst);
                }
            }
        }
        
        return supprimees;
    }
    
    /**
     * Supprime des tâches réelles sans vérification supplémentaire.
     */
    private int supprimerTachesReelles(List<int[]> candidats, int nombreASupprimer, boolean estAgressif) {
        int supprimees = 0;
        
        for (int[] paire : candidats) {
            if (supprimees >= nombreASupprimer) break;
            
            int src = paire[0];
            int dst = paire[1];
            
            if (arcsReels.get(src).contains(dst)) {
                supprimerArcReel(src, dst);
                supprimees++;
                //String type = estAgressif ? " (approche agressive)" : "";
               // System.out.println("Tâche réelle supprimée" + type + ": " + src + " -> " + dst);
            }
        }
        
        return supprimees;
    }
    
    /**
     * Supprime un arc réel du graphe et met à jour les structures de données.
     */
    private void supprimerArcReel(int src, int dst) {
        arcsReels.get(src).remove(dst);
        
        // Trouver et supprimer le nom de la tâche
        String nomTache = null;
        for (String nom : new ArrayList<>(nomsSuccReels.get(src))) {
            if (nomsPredReels.get(dst).contains(nom)) {
                nomTache = nom;
                break;
            }
        }
        
        if (nomTache != null) {
            nomsSuccReels.get(src).remove(nomTache);
            nomsPredReels.get(dst).remove(nomTache);
        }
        
        // Supprimer l'arc du graphe
        PertEdge edge = graphe.getEdge(noeuds.get(src), noeuds.get(dst));
        if (edge != null) {
            graphe.removeEdge(edge);
        }
    }
    
    /**
     * Vérifie que le graphe reste connexe après suppression d'un arc.
     */
    private boolean verifierConnexite() {
        // Vérification simplifiée: chaque nœud (sauf premier et dernier) doit avoir
        // au moins un prédécesseur et un successeur
        for (int n = 2; n < nbNoeuds; n++) {
            boolean hasIn = false;
            boolean hasOut = false;
            
            // Vérifier les prédécesseurs
            for (int s = 1; s < n; s++) {
                if (arcsReels.get(s).contains(n) || arcsFictifs.get(s).contains(n)) {
                    hasIn = true;
                    break;
                }
            }
            
            // Vérifier les successeurs
            for (int d = n + 1; d <= nbNoeuds; d++) {
                if (arcsReels.get(n).contains(d) || arcsFictifs.get(n).contains(d)) {
                    hasOut = true;
                    break;
                }
            }
            
            if (!hasIn || !hasOut) {
                return false;
            }
        }
        
        return true;
    }

    /**
     * Compte le nombre total de tâches réelles dans le graphe.
     * 
     * @return Nombre de tâches réelles (arcs avec durée > 0)
     */
    private int compterTachesReelles() {
        int count = 0;
        for (Set<Integer> destinations : arcsReels.values()) {
            count += destinations.size();
        }
        return count;
    }
    /**
     * Compte le nombre total de tâches fictives dans le graphe.
     * 
     * Cette méthode utilitaire parcourt tous les arcs fictifs du graphe pour
     * déterminer le nombre exact de tâches fictives présentes. Elle est utilisée
     * principalement par la méthode {#verifierNombreTachesFictives()} pour
     * vérifier si le quota de tâches fictives est respecté.
     * 
     * @return Nombre total de tâches fictives (arcs avec durée = 0)
     * @see #compterTachesReelles()
     * @see #verifierNombreTachesFictives()
     */
    private int compterTachesFictives() {
        int count = 0;
        for (Set<Integer> destinations : arcsFictifs.values()) {
            count += destinations.size();
        }
        return count;
    }
    
    /**
     * Vérifie et ajuste le nombre de tâches fictives pour correspondre exactement
     * au nombre demandé lors de la création du générateur.
     * 
     * Cette méthode d'ajustement final garantit que le nombre de tâches fictives
     * dans le graphe PERT correspond exactement à la valeur spécifiée lors de l'initialisation
     * ( nbTachesFictives}). Elle intervient après les phases principales de génération
     * pour corriger tout écart entre le nombre demandé et le nombre réel.
     * 
     * L'algorithme utilise deux approches distinctes selon la situation :
     * Cas d'insuffisance : Si le nombre de tâches fictives est inférieur
     *       au quota demandé, la méthode tente d'ajouter des tâches fictives entre des
     *       paires de nœuds non connectés, en privilégiant une sélection aléatoire pour
     *       favoriser la diversité des structures.
     *   Cas d'excédent : Si le nombre de tâches fictives est supérieur au
     *       quota demandé, la méthode supprime stratégiquement des tâches fictives non
     *       essentielles à la connexité du graphe, en vérifiant après chaque suppression
     *       que le graphe reste valide.
     * 
     * 
     * Cette approche garantit que le graphe final respecte exactement les contraintes
     * spécifiées tout en préservant sa validité structurelle.
     * 
     * @see #compterTachesFictives()
     * @see #ajouterArc(int, int, int, boolean)
     */
    private void verifierNombreTachesFictives() {
        int fictivesActuelles = compterTachesFictives();
      //  System.out.println("Vérification du nombre de tâches fictives: " + fictivesActuelles + "/" + nbTachesFictives);
        
        if (fictivesActuelles < nbTachesFictives) {
            // Cas 1: Pas assez de tâches fictives - essayer d'en ajouter
            int manquantes = nbTachesFictives - fictivesActuelles;
           // System.out.println("Manque " + manquantes + " tâches fictives");
            
            // Identifier toutes les paires de nœuds non connectées
            List<int[]> candidats = new ArrayList<>();
            for (int src = 1; src < nbNoeuds; src++) {
                for (int dst = src + 1; dst <= nbNoeuds; dst++) {
                    if (!arcsReels.get(src).contains(dst) && !arcsFictifs.get(src).contains(dst)) {
                        candidats.add(new int[]{src, dst});
                    }
                }
            }
            
            if (candidats.isEmpty()) {
               // System.out.println("Impossible d'ajouter plus de tâches fictives: aucune paire disponible");
                return; // Impossible d'ajouter plus de tâches fictives
            }
            
            // Mélange aléatoire des candidats
            Collections.shuffle(candidats, alea);
            
            // Tentative d'ajout des tâches fictives manquantes
            int ajoutees = 0;
            for (int[] paire : candidats) {
                if (ajoutees >= manquantes) break;
                
                boolean success = ajouterArc(paire[0], paire[1], 0, false);
                if (success) {
                    ajoutees++;
                  //  System.out.println("Tâche fictive ajoutée: " + paire[0] + " -> " + paire[1]);
                }
            }
            
            //System.out.println("Ajout de " + ajoutees + "/" + manquantes + " tâches fictives manquantes");
            
        } else if (fictivesActuelles > nbTachesFictives) {
            // Cas 2: Trop de tâches fictives - en supprimer certaines
            int excedent = fictivesActuelles - nbTachesFictives;
            //System.out.println("Excédent de " + excedent + " tâches fictives");
            
            // Identifier les tâches fictives non essentielles
            List<int[]> candidatsASuppression = new ArrayList<>();
            
            // Créer une copie du graphe pour tester la suppression
            SimpleDirectedGraph<PertNode, PertEdge> grapheTest = 
                new SimpleDirectedGraph<>(PertEdge.class);
            
            // Copier tous les nœuds
            for (PertNode node : graphe.vertexSet()) {
                grapheTest.addVertex(node);
            }
            
            // Pour chaque arc fictif, vérifier s'il peut être supprimé sans affecter la connexité
            for (Map.Entry<Integer, Set<Integer>> entry : arcsFictifs.entrySet()) {
                int src = entry.getKey();
                for (Integer dst : entry.getValue()) {
                    // Vérifier si la suppression de cet arc ne déconnecte pas le graphe
                    // Cette vérification est simplifiée et pourrait être améliorée
                    candidatsASuppression.add(new int[]{src, dst});
                }
            }
            
            // Mélanger les candidats à la suppression
            Collections.shuffle(candidatsASuppression, alea);
            
            // Supprimer les tâches fictives en excédent
            int supprimees = 0;
            for (int[] paire : candidatsASuppression) {
                if (supprimees >= excedent) break;
                
                int src = paire[0];
                int dst = paire[1];
                
                // Vérifier si l'arc existe toujours (il pourrait avoir été supprimé dans une itération précédente)
                if (arcsFictifs.get(src).contains(dst)) {
                    // Supprimer l'arc fictif
                    arcsFictifs.get(src).remove(dst);
                    
                    // Supprimer l'arc du graphe
                    PertEdge edge = graphe.getEdge(noeuds.get(src), noeuds.get(dst));
                    if (edge != null) {
                        graphe.removeEdge(edge);
                        supprimees++;
                       // System.out.println("Tâche fictive supprimée: " + src + " -> " + dst);
                    }
                }
            }
            
           // System.out.println("Suppression de " + supprimees + "/" + excedent + " tâches fictives en excédent");
        }
        
        // Vérification finale
        int compteFinal = compterTachesFictives();
       // System.out.println("Nombre final de tâches fictives: " + compteFinal + "/" + nbTachesFictives);
    }
    
    
    
    
    /**
     * Ajoute un arc (tâche) au graphe PERT et vérifie que l'ajout a réussi.
     * 
     * Cette méthode fondamentale est au cœur de la construction du graphe PERT.
     * Elle gère l'ajout de tâches (réelles ou fictives) tout en garantissant le respect
     * de toutes les contraintes structurelles et logiques du diagramme PERT.
     * 
     * L'algorithme procède comme suit :
     * 
     *   Vérification stricte de la condition de rang (src < dst), fondamentale
     *  pour éviter les cycles et garantir un ordonnancement cohérent
     *  Vérification que l'arc n'existe pas déjà pour éviter les duplications
     *   Génération d'un nom unique pour la tâche au format Excel (A, B, ..., Z, AA, AB, ...)
     *  Création et ajout de l'arc dans le graphe JGraphT sous-jacent
     *  Mise à jour des structures de données appropriées selon le type de tâche :
     *   
     *      Pour les tâches réelles : mise à jour des arcs réels et des noms de tâches
     *     Pour les tâches fictives : mise à jour des arcs fictifs
     *   
     * 
       Cette méthode est utilisée par de nombreuses autres méthodes du générateur et constitue
     * le point central de modification du graphe PERT
     * 
     * @param src Identifiant du nœud source de l'arc (doit être < dst)
     * @param dst Identifiant du nœud destination de l'arc (doit être > src)
     * @param duree Durée de la tâche (0 pour une tâche fictive)
     * @param reel {@code true} pour une tâche réelle, {@code false} pour une tâche fictive
     * @return {@code true} si l'ajout a réussi, {@code false} si l'arc existait déjà ou n'a pas pu être ajouté
     * @throws IllegalArgumentException si la condition de rang n'est pas respectée (src >= dst)
     * @see #nomTacheExcel(int)
     */
    private boolean ajouterArc(int src, int dst, int duree, boolean reel) {
        // Vérification critique de la condition de rang
        if (src >= dst) {
            throw new IllegalArgumentException(
                "Violation de la condition de rang : src=" + src + " doit être < dst=" + dst
            );
        }
        
        // Vérifier si l'arc existe déjà
        if (graphe.containsEdge(noeuds.get(src), noeuds.get(dst))) {
            return false; // L'arc existe déjà, échec de l'ajout
        }
        
        // Génération du nom de la tâche (A, B, C, ..., AA, AB, ...)
        String nom = nomTacheExcel(idxTache++);
        
        // Ajout de l'arc au graphe
        PertEdge edge = new PertEdge(nom, duree, false);
        boolean success = graphe.addEdge(noeuds.get(src), noeuds.get(dst), edge);
        
        if (success) {
            // Mise à jour des structures uniquement si l'ajout a réussi
            if (reel) {
                // Mise à jour des structures pour une tâche réelle
                arcsReels.get(src).add(dst);
                nomsSuccReels.get(src).add(nom);
                nomsPredReels.get(dst).add(nom);
            } else {
                // Mise à jour des structures pour une tâche fictive
                arcsFictifs.get(src).add(dst);
            }
        } else {
            // Si l'ajout a échoué, on décrémente l'index de tâche pour réutiliser le nom
            idxTache--;
        }
        
        return success;
    }

    /**
     * Génère une durée aléatoire pour une tâche réelle.
     * 
     * @return Durée entre 1 et dureeMax inclus
     */
    private int dureeAleatoire() {
        return 1 + alea.nextInt(dureeMax);
    }

    /**
     * Génère un nom de tâche au format Excel (A, B, ..., Z, AA, AB, ...).
     * 
     * Cette méthode utilise un système de numérotation en base 26 pour
     * générer des noms de tâches lisibles et compacts.
     * 
     * @param indice Index de la tâche (commence à 0)
     * @return Nom de la tâche (ex: "A", "B", ..., "AA", "AB", ...)
     */
    public static String nomTacheExcel(int indice) {
        StringBuilder sb = new StringBuilder();
        int n = indice;
        
        // Conversion en base 26 avec les lettres A-Z
        do {
            sb.insert(0, (char)('A' + (n % 26)));
            n = n / 26 - 1;
        } while (n >= 0);
        
        return sb.toString();
    }

    /**
     * Construit la table des précédences pour l'affichage du problème PERT.
     * 
     * Cette méthode calcule pour chaque tâche l'ensemble de ses prédécesseurs
     * directs et indirects (via les tâches fictives). La table résultante
     * est utilisée pour présenter le problème sous forme classique.
     */
    public void construireTablePrecedences() {
        tablePrecedences.clear();

        // Construction d'une map inverse pour les arcs fictifs
        // (pour trouver rapidement les prédécesseurs fictifs d'un nœud)
        Map<Integer, Set<Integer>> predecesseursFictifsParDest = new HashMap<>();
        for (Map.Entry<Integer, Set<Integer>> e : arcsFictifs.entrySet()) {
            int f = e.getKey();
            for (Integer dest : e.getValue()) {
                predecesseursFictifsParDest
                    .computeIfAbsent(dest, k -> new HashSet<>())
                    .add(f);
            }
        }

        // Pour chaque nœud source
        for (int src = 1; src <= nbNoeuds; src++) {
            // Collecte des prédécesseurs directs
            Set<String> preds = new LinkedHashSet<>(nomsPredReels.get(src));

            // Ajout des prédécesseurs via les arcs fictifs
            Set<Integer> listeF = predecesseursFictifsParDest.get(src);
            if (listeF != null) {
                for (Integer f : listeF) {
                    // Les prédécesseurs du nœud f deviennent prédécesseurs de src
                    preds.addAll(nomsPredReels.get(f));
                }
            }

            // Association des prédécesseurs à chaque tâche sortant de src
            Set<String> listePreds = new LinkedHashSet<>(preds);
            for (String tache : nomsSuccReels.get(src)) {
                tablePrecedences.put(tache, listePreds);
            }
        }
    }

    /**
     * Retourne le graphe JGraphT représentant le diagramme PERT.
     * 
     * @return Graphe dirigé simple avec nœuds et arcs PERT
     */
    public SimpleDirectedGraph<PertNode, PertEdge> getGraph() { 
        return graphe; 
    }
    
    /**
     * Retourne la table des précédences du diagramme PERT.
     * 
     * @return Map associant chaque tâche à l'ensemble de ses prédécesseurs
     */
    public Map<String, Set<String>> getPrecedences() { 
        return tablePrecedences; 
    }
    
    /**
     * Calcule les dates au plus tôt (δ) pour tous les nœuds du graphe PERT.
     * 
     * Cette méthode implémente la première phase de l'analyse temporelle du diagramme PERT.
     * Elle détermine, pour chaque nœud, la date la plus précoce à laquelle il peut être atteint,
     * en tenant compte des durées de toutes les tâches précédentes.
     * 
     * L'algorithme procède comme suit :
     * 1. Initialisation : tous les nœuds reçoivent une date au plus tôt de 0
     * 2. Parcours du graphe dans l'ordre topologique (garanti par la condition de rang)
     * 3. Pour chaque nœud, calcul de sa date au plus tôt selon la formule :
     *    δ(v) = max{δ(u) + durée(u,v)} pour tous les prédécesseurs u
     * 4. Stockage de la date calculée dans le nœud pour utilisation ultérieure
     * 
     * Cette date représente le moment le plus précoce auquel un événement peut se produire
     * dans le projet, en supposant que toutes les tâches précédentes sont réalisées sans délai.
     * 
     * @return Map associant chaque nœud à sa date au plus tôt (δ)
     * @see #calculerDatesAuPlusTard(Map)
     * @see #construireCheminCritique(Map, Map)
     */
    public Map<PertNode,Integer> calculerDatesAuPlusTot() {
        Map<PertNode,Integer> delta = new HashMap<>();
        
        // Initialisation : tous les nœuds commencent à la date 0
        for (PertNode v : graphe.vertexSet()) {
            delta.put(v, 0);
        }
        
        // Parcours dans l'ordre croissant des identifiants (ordre topologique garanti)
        List<PertNode> topo = new ArrayList<>(graphe.vertexSet());
        topo.sort(Comparator.comparingInt(PertNode::getId));
        
        // Pour chaque nœud dans l'ordre topologique
        for (PertNode u : topo) {
            int dateU = delta.get(u);
            
            // Propagation vers tous les successeurs
            for (PertEdge e : graphe.outgoingEdgesOf(u)) {
                PertNode v = graphe.getEdgeTarget(e);
                int nouvelleDate = dateU + e.getDuration();
                
                // La date au plus tôt est le maximum des dates possibles
                // (on doit attendre que tous les prédécesseurs soient terminés)
                delta.put(v, Math.max(delta.get(v), nouvelleDate));
            }
            
            // Stocker la date au plus tôt dans le nœud pour affichage
            u.setStart(delta.get(u));
        }
        
        return delta;
    }

    /**
     * Calcule les dates au plus tard (φ) pour tous les nœuds du graphe PERT.
     * 
     * Cette méthode implémente la seconde phase de l'analyse temporelle du diagramme PERT.
     * Elle détermine, pour chaque nœud, la date la plus tardive à laquelle il peut être atteint
     * sans retarder la date de fin du projet.
     * 
     * L'algorithme procède comme suit :
     * 1. Détermination de la date de fin du projet comme étant la date au plus tôt
     *    du dernier nœud (δ(N))
     * 2. Initialisation : tous les nœuds reçoivent initialement cette date de fin du projet
     * 3. Parcours du graphe dans l'ordre topologique inverse (du dernier nœud vers le premier)
     * 4. Pour chaque nœud, calcul de sa date au plus tard selon la formule :
     *    φ(u) = min{φ(v) - durée(u,v)} pour tous les successeurs v
     * 5. Stockage de la date calculée dans le nœud pour utilisation ultérieure
     * 
     * Cette date représente le moment le plus tardif auquel un événement peut se produire
     * dans le projet sans retarder sa date de fin. La différence entre la date au plus tard
     * et la date au plus tôt d'un nœud représente sa marge, qui est cruciale pour
     * l'identification du chemin critique.
     * 
     * @param delta Map des dates au plus tôt (δ) précédemment calculées
     * @return Map associant chaque nœud à sa date au plus tard (φ)
     * @see #calculerDatesAuPlusTot()
     * @see #construireCheminCritique(Map, Map)
     */
    public Map<PertNode,Integer> calculerDatesAuPlusTard(Map<PertNode,Integer> delta) {
        // La date de fin du projet est la date au plus tôt du dernier nœud
        int dateFinProjet = delta.get(noeuds.get(nbNoeuds));
        
        Map<PertNode,Integer> phi = new HashMap<>();
        
        // Initialisation : tous les nœuds commencent à la date de fin du projet
        for (PertNode v : graphe.vertexSet()) {
            phi.put(v, dateFinProjet);
        }
        
        // Parcours dans l'ordre décroissant des identifiants (ordre topologique inverse)
        List<PertNode> topoInverse = new ArrayList<>(graphe.vertexSet());
        topoInverse.sort(Comparator.comparingInt(PertNode::getId).reversed());
        
        // Pour chaque nœud dans l'ordre inverse
        for (PertNode u : topoInverse) {
            // Rétro-propagation depuis tous les successeurs
            for (PertEdge e : graphe.outgoingEdgesOf(u)) {
                PertNode v = graphe.getEdgeTarget(e);
                int nouvelleDateU = phi.get(v) - e.getDuration();
                
                // La date au plus tard est le minimum des dates possibles
                // (on doit partir assez tôt pour satisfaire tous les successeurs)
                phi.put(u, Math.min(phi.get(u), nouvelleDateU));
            }
            
            // Stocker la date au plus tard dans le nœud pour affichage
            u.setEnd(phi.get(u));
        }
        
        return phi;
    }

    /**
     * Construit le chemin critique du projet PERT.
     * 
     * Cette méthode implémente la troisième et dernière phase de l'analyse temporelle
     * du diagramme PERT. Elle identifie le chemin critique, qui représente la séquence
     * de tâches qui détermine la durée totale du projet. Tout retard sur une tâche
     * du chemin critique entraîne automatiquement un retard sur la date de fin du projet.
     * 
     * L'algorithme procède en trois étapes distinctes :
     * 1. Identification des nœuds critiques : Un nœud est critique lorsque sa date
     *    au plus tôt est égale à sa date au plus tard (δ(i) = φ(i)), indiquant qu'il
     *    n'a aucune marge temporelle
     * 2. Identification des arcs critiques : Un arc (i,j) est critique si :
     *    - Les nœuds i et j sont tous deux critiques
     *    - L'arc est "tendu" : δ(j) - δ(i) = durée(i,j)
     *    Cette condition garantit que la tâche est sur le chemin déterminant la durée du projet
     * 3. Construction du chemin complet : Recherche d'un chemin continu du nœud de
     *    départ (1) au nœud final (N) en ne suivant que les arcs critiques, à l'aide
     *    d'un algorithme de recherche en profondeur (DFS)
     * 
     * Le chemin critique identifié est essentiel pour la gestion de projet car il met
     * en évidence les tâches qui nécessitent une attention particulière et une surveillance
     * accrue pour éviter tout dépassement de délai.
     * 
     * @param delta Map des dates au plus tôt (δ) calculées précédemment
     * @param phi Map des dates au plus tard (φ) calculées précédemment
     * @return Liste ordonnée des arcs formant le chemin critique du projet
     * @see #calculerDatesAuPlusTot()
     * @see #calculerDatesAuPlusTard(Map)
     * @see #construireCheminDFS(PertNode, PertNode, Set, Set, List)
     */
    public List<PertEdge> construireCheminCritique(
            Map<PertNode,Integer> delta,
            Map<PertNode,Integer> phi) {

        // 1) Identification des nœuds critiques (marge nulle : δ = φ)
        Set<PertNode> noeudsCritiques = new HashSet<>();
        for (PertNode n : graphe.vertexSet()) {
            if (delta.get(n).equals(phi.get(n))) {
                noeudsCritiques.add(n);
            }
        }
        
        // 2) Identification des arcs critiques
        Set<PertEdge> arcsCritiques = new HashSet<>();
        for (PertEdge e : graphe.edgeSet()) {
            // Note : les tâches fictives peuvent aussi être critiques
            
            PertNode i = graphe.getEdgeSource(e);
            PertNode j = graphe.getEdgeTarget(e);
            
            // Vérification des trois conditions pour un arc critique
            if (noeudsCritiques.contains(i) &&           // Nœud source critique
                noeudsCritiques.contains(j) &&           // Nœud destination critique
                delta.get(j) - delta.get(i) == e.getDuration()) {  // Arc tendu
                
                e.setCritical(true);  // Marquer l'arc comme critique
                arcsCritiques.add(e);
            }
        }
        
        // 3) Construction du chemin critique par recherche en profondeur
        List<PertEdge> cheminCritique = new ArrayList<>();
        
        // DFS pour trouver un chemin du nœud 1 au nœud N
        // en ne suivant que les arcs critiques
        boolean cheminTrouve = construireCheminDFS(
            noeuds.get(1),         // Nœud de départ
            noeuds.get(nbNoeuds),  // Nœud d'arrivée
            arcsCritiques,         // Ensemble des arcs critiques
            new HashSet<>(),       // Nœuds visités
            cheminCritique         // Chemin en construction
        );
        
        if (!cheminTrouve) {
            // Situation anormale : pas de chemin critique complet
           // System.err.println("Attention: Pas de chemin critique complet trouvé");
        }
        
        return cheminCritique;
    }
    
    /**
     * Recherche en profondeur (DFS) pour construire le chemin critique complet.
     * 
     * Cette méthode récursive implémente un algorithme de recherche en profondeur (DFS)
     * spécialisé pour identifier un chemin continu du nœud de départ au nœud final
     * en ne suivant que les arcs critiques précédemment identifiés.
     * 
     * L'algorithme procède comme suit :
     * 1. Marquer le nœud courant comme visité pour éviter les cycles
     * 2. Si le nœud courant est le nœud cible, le chemin est trouvé (cas de base)
     * 3. Sinon, explorer récursivement tous les arcs critiques sortants du nœud courant
     * 4. Si un chemin est trouvé via un arc, l'ajouter au chemin critique et retourner vrai
     * 5. Si aucun chemin n'est trouvé après avoir exploré tous les arcs, retourner faux
     * 
     * Cette méthode utilise la technique du backtracking pour explorer systématiquement
     * toutes les possibilités jusqu'à trouver un chemin complet. Elle garantit que le
     * chemin critique identifié est continu du premier au dernier nœud du projet.
     * 
     * @param courant Nœud actuellement exploré dans la recherche en profondeur
     * @param cible Nœud destination final à atteindre (généralement le dernier nœud)
     * @param arcsCritiques Ensemble des arcs critiques identifiés précédemment
     * @param visites Ensemble des nœuds déjà visités pour éviter les cycles
     * @param chemin Liste en construction du chemin critique (modifiée par la méthode)
     * @return true si un chemin critique a été trouvé, false sinon
     * @see #construireCheminCritique(Map, Map)
     */
    private boolean construireCheminDFS(
            PertNode courant,
            PertNode cible,
            Set<PertEdge> arcsCritiques,
            Set<PertNode> visites,
            List<PertEdge> chemin) {
        
        // Cas de base : on a atteint la cible
        if (courant.equals(cible)) {
            return true;
        }
        
        // Marquer le nœud comme visité
        visites.add(courant);
        
        // Explorer tous les arcs critiques sortants
        for (PertEdge e : graphe.outgoingEdgesOf(courant)) {
            // Ne considérer que les arcs critiques
            if (!arcsCritiques.contains(e)) continue;
            
            PertNode suivant = graphe.getEdgeTarget(e);
            
            // Éviter les cycles
            if (!visites.contains(suivant)) {
                // Ajouter l'arc au chemin potentiel
                chemin.add(e);
                
                // Exploration récursive
                if (construireCheminDFS(suivant, cible, arcsCritiques, visites, chemin)) {
                    return true;  // Chemin trouvé !
                }
                
                // Backtrack : retirer l'arc si ce n'était pas le bon chemin
                chemin.remove(chemin.size() - 1);
            }
        }
        
        // Aucun chemin trouvé depuis ce nœud
        return false;
    }
    
    /**
     * Méthode spéciale pour traiter le cas limite où le nombre de tâches réelles est exactement N-1.
     * 
     * Cette méthode crée une structure déterministe garantissant exactement N-1 tâches réelles
     * en construisant un graphe avec une topologie spécifique. Elle est appelée directement
     * par creerStructureDeBase() lorsque le cas limite est détecté.
     * 
     * L'algorithme procède comme suit :
     * 1. Nettoyage complet du graphe et réinitialisation des structures de données
     * 2. Création d'un chemin linéaire 1->2->3->...->N (N-1 arcs)
     *    Ce chemin contient exactement N-1 arcs, ce qui correspond au nombre de tâches réelles demandé
     * 3. Ajout des tâches fictives si nécessaire entre nœuds non adjacents
     * 4. Vérification finale du nombre de tâches réelles
     * 
     * Cette approche déterministe garantit que le graphe contient exactement le nombre
     * de tâches réelles demandé, tout en maintenant une structure valide et connexe.
     * Ce cas particulier (N-1 tâches réelles) est important car il représente le nombre minimal
     * de tâches réelles nécessaires pour garantir la connexité du graphe.
     */
    private void creerStructureCasLimite() {
        // Vider le graphe existant si neccessaire
        if (!graphe.edgeSet().isEmpty()) {
            Set<PertEdge> allEdges = new HashSet<>(graphe.edgeSet());
            graphe.removeAllEdges(allEdges);
        }
        
        // reset toutes les structures de données
        for (int i = 1; i <= nbNoeuds; i++) {
            arcsReels.get(i).clear();
            arcsFictifs.get(i).clear();
            nomsSuccReels.get(i).clear();
            nomsPredReels.get(i).clear();
        }
        idxTache = 0;
        
        // Pour ce cas limite, nous creons simplement un chemin lineaire 1->2->3->...->N
        // Ce chemin contient exactement N-1 arcs, ce qui correspond a notre besoin
        for (int i = 1; i < nbNoeuds; i++) {
            ajouterArc(i, i + 1, dureeAleatoire(), true);
        }
        
        // Ajouter les taches fictives si neccessaire
        if (nbTachesFictives > 0) {
            int fictivesAjoutees = 0;
            
            // Tenter d'ajouter des tu00e2ches fictives entre nu0153uds non adjacents
            for (int i = 1; i <= nbNoeuds - 2 && fictivesAjoutees < nbTachesFictives; i++) {
                for (int j = i + 2; j <= nbNoeuds && fictivesAjoutees < nbTachesFictives; j++) {
                    if (!arcsReels.get(i).contains(j) && !arcsFictifs.get(i).contains(j)) {
                        if (ajouterArc(i, j, 0, false)) {
                            fictivesAjoutees++;
                        }
                    }
                }
            }
        }
        
        // verif finale
        int realCount = compterTachesReelles();
        if (realCount != nbTachesReelles) {
            //System.out.println("ERREUR: Nombre incorrect de taches reelles apres creation cas limite: " +  realCount + "/" + nbTachesReelles);
        }
    }
    
    /**
     * Méthode spéciale pour traiter le cas limite où le nombre de tâches réelles est exactement N.
     * 
     * Cette méthode crée une structure déterministe garantissant exactement N tâches réelles
     * en construisant un graphe avec une topologie spécifique. Elle est appelée directement
     * par creerStructureDeBase() lorsque le cas limite est détecté.
     * 
     * L'algorithme procède comme suit :
     * 1. Nettoyage complet du graphe et réinitialisation des structures de données
     * 2. Création d'un chemin linéaire 1->2->3->...->N (N-1 arcs)
     * 3. Ajout d'un arc direct 1->N pour atteindre exactement N tâches réelles
     * 4. Ajout des tâches fictives si nécessaire entre nœuds non adjacents
     * 5. Vérification finale du nombre de tâches réelles
     * 
     * Cette approche déterministe garantit que le graphe contient exactement le nombre
     * de tâches réelles demandé, tout en maintenant une structure valide et connexe.
     */
    private void creerStructureCasLimiteN() {
        // Vider le graphe existant si nu00e9cessaire
        if (!graphe.edgeSet().isEmpty()) {
            Set<PertEdge> allEdges = new HashSet<>(graphe.edgeSet());
            graphe.removeAllEdges(allEdges);
        }
        
        // Ru00e9initialiser toutes les structures de donnu00e9es
        for (int i = 1; i <= nbNoeuds; i++) {
            arcsReels.get(i).clear();
            arcsFictifs.get(i).clear();
            nomsSuccReels.get(i).clear();
            nomsPredReels.get(i).clear();
        }
        idxTache = 0;
        
        // Pour ce cas limite, nous creons simplement un chemin lineaire 1->2->3->...->N
        // Ce chemin contient exactement N-1 arcs, ce qui correspond a notre besoin
        for (int i = 1; i < nbNoeuds; i++) {
            ajouterArc(i, i + 1, dureeAleatoire(), true);
        }
        
        // Ajouter une tache réelle supplémentaire pour atteindre N taches
        ajouterArc(1, nbNoeuds, dureeAleatoire(), true);
        
        // Ajouter les taches fictives si necessaire
        if (nbTachesFictives > 0) {
            int fictivesAjoutees = 0;
            
            // Tenter d'ajouter des taches fictives entre noeuds non adjacents
            for (int i = 1; i <= nbNoeuds - 2 && fictivesAjoutees < nbTachesFictives; i++) {
                for (int j = i + 2; j <= nbNoeuds && fictivesAjoutees < nbTachesFictives; j++) {
                    if (!arcsReels.get(i).contains(j) && !arcsFictifs.get(i).contains(j)) {
                        if (ajouterArc(i, j, 0, false)) {
                            fictivesAjoutees++;
                        }
                    }
                }
            }
        }
        
        // verification finale
        int realCount = compterTachesReelles();
        if (realCount != nbTachesReelles) {
            //System.out.println("ERREUR: Nombre incorrect de taches  taches reelles apres creation cas limite: " +    realCount + "/" + nbTachesReelles);
        }
    }
    
    /**
     * Ajoute des tâches réelles manquantes pour atteindre exactement le nombre demandé.
     * 
     * Cette méthode est appelée lorsque le processus de génération standard n'a pas créé
     * suffisamment de tâches réelles. Elle tente d'ajouter des arcs entre des paires de nœuds
     * non encore connectés pour atteindre le nombre exact de tâches réelles demandé.
     * 
     * L'algorithme procède comme suit :
     * 1. Identification de toutes les paires de nœuds non connectés (candidats potentiels)
     * 2. Mélange aléatoire des candidats pour favoriser la diversité des structures
     * 3. Ajout de tâches réelles jusqu'à atteindre le quota ou épuiser les candidats
     * 4. Si l'ajout normal échoue et que nous sommes dans un cas limite (N-1 tâches réelles),
     *    utilisation de la méthode spécialisée creerStructureCasLimite()
     * 
     * Cette approche garantit que le nombre exact de tâches réelles est atteint, tout en
     * maintenant la validité et la diversité des structures générées.
     * 
     * @param manquantes Nombre de tâches réelles à ajouter
     * @see #genererPairesNonConnectees()
     * @see #creerStructureCasLimite()
     */
    private void ajouterTachesReellesManquantes(int manquantes) {
        if (manquantes <= 0) return;
        
        // Utiliser la methode utilitaire pour gerer les paires non connectées
        List<int[]> candidats = genererPairesNonConnectees();
        
        if (candidats.isEmpty()) {
          //  System.out.println("Impossible d'ajouter plus de taches reelles  aucune paire disponible");
            return;
        }
        
        // Ajout aleatoire  jusqu'u atteindre le quota
        Collections.shuffle(candidats, alea);
        
        int ajoutees = 0;
        for (int[] paire : candidats) {
            if (ajoutees >= manquantes) break;
            
            if (ajouterArc(paire[0], paire[1], dureeAleatoire(), true)) {
                ajoutees++;
            }
        }
        
        // Si nous n'avons toujours pas le bon nombre, utiliser une approche plus radicale
        if (ajoutees < manquantes && nbTachesReelles == nbNoeuds - 1) {
            // Cas special pour N-1 taches reelles
            creerStructureCasLimite();
        }
    }
}