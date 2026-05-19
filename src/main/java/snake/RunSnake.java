package snake;

import javax.swing.SwingUtilities;

public class RunSnake {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new GUI());
    }
}
