package edu.quiz;

import edu.quiz.ui.*;
import javax.swing.*;

public final class App {
    private App() {
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            Theme.install();
            new WelcomeFrame().setVisible(true);
        });
    }
}
