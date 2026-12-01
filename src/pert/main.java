package pert;

public class main {

	public static void main(String[] args) {
		
		
		int nbNoeuds =20, nbReelles = 25, nbFictives = 12, dureeMax = 10;
        PertGenerator gen = new PertGenerator(nbNoeuds, nbReelles, nbFictives, dureeMax);
        long startMain = System.currentTimeMillis();
        gen.generatePertExercise();
        long endMain = System.currentTimeMillis();
        double totalSecs = (endMain - startMain) / 1000.0;
        System.out.printf("Temps total depuis main : %.3f secondes%n", totalSecs);
        String fileName = "mfk5";
        GraphEditorUtils.saveGraph("graphs/" +fileName+ ".xml", fileName, gen.getGraph());
        System.out.println("Graphe " + fileName + " exporté ! ");
        //gen.getPrecedences().forEach((k, v) -> System.out.printf("%s -> %s%n", k, v));
       
	}

}
