package snake;

import javax.swing.ImageIcon;
import javax.swing.JFrame;

public class GUI extends JFrame {

    public GUI() {
        this.add(new GamePanel());
        this.setTitle("Snake Game");
        ImageIcon icon = new ImageIcon(getClass().getResource("/images/titlebarico/snake_icon.png"));
        this.setIconImage(icon.getImage());
        this.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        this.setResizable(false);
        this.pack();
        this.setVisible(true);
        this.setLocationRelativeTo(null);
    }
}
