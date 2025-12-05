import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.*;
import java.util.List;

/*
 * ChatBotGUI.java
 * Mini QA Chatbot with:
 *  - File-based persistence (knowledge saved to data/knowledge.txt)
 *  - Swing GUI (chat area, input, Teach flow)
 *  - Simple NLP matching: exact/contains and Levenshtein best-match
 *  - Optional TTS speak method (FreeTTS) if you add the jar
 *
 * How to run:
 * 1. Save this file as ChatBotGUI.java
 * 2. Compile: javac ChatBotGUI.java
 * 3. Run: java ChatBotGUI
 *
 * Knowledge file format: each line = question ||| answer
 * (questions and answers stored in lowercase keys for matching)
 */

public class ChatBotGUI extends JFrame {
    private static final String DATA_DIR = "data";
    private static final String KB_FILE = DATA_DIR + File.separator + "knowledge.txt";
    private static final String DELIM = "|||";

    private JTextArea chatArea;
    private JTextField inputField;
    private JButton askBtn, teachBtn, saveBtn, speakBtn, listenBtn; // listen is placeholder
    private LinkedHashMap<String, String> knowledge; // preserve order

    public ChatBotGUI() {
        super("Mini QA Chatbot (Persistent + GUI)");
        knowledge = new LinkedHashMap<>();
        loadKnowledge();

        initComponents();
        appendBot("Hello! I'm your Mini QA Bot. Ask me anything or teach me new answers.");
    }

    private void initComponents() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(700, 500);
        setLocationRelativeTo(null);

        chatArea = new JTextArea();
        chatArea.setEditable(false);
        chatArea.setLineWrap(true);
        chatArea.setWrapStyleWord(true);
        chatArea.setFont(new Font("SansSerif", Font.PLAIN, 14));
        JScrollPane scroll = new JScrollPane(chatArea, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);

        inputField = new JTextField();
        inputField.addActionListener(e -> ask());

        askBtn = new JButton("Ask");
        askBtn.addActionListener(e -> ask());

        teachBtn = new JButton("Teach");
        teachBtn.addActionListener(e -> teachFlow());

        saveBtn = new JButton("Save KB");
        saveBtn.addActionListener(e -> {
            saveKnowledge();
            appendBot("Knowledge saved to disk.");
        });

        speakBtn = new JButton("Speak (TTS)");
        speakBtn.addActionListener(e -> {
            String lastBot = lastBotMessage();
            if (lastBot != null) {
                speakText(lastBot);
            } else appendBot("No bot message to speak.");
        });

        listenBtn = new JButton("Listen (Optional)");
        listenBtn.addActionListener(e -> {
            // placeholder for voice input
            appendBot("Voice input not enabled. See README: integrates CMU Sphinx for speech-to-text.");
        });

        JPanel bottom = new JPanel(new BorderLayout(6, 6));
        bottom.add(inputField, BorderLayout.CENTER);

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        btnPanel.add(askBtn);
        btnPanel.add(teachBtn);
        btnPanel.add(saveBtn);
        btnPanel.add(speakBtn);
        btnPanel.add(listenBtn);

        bottom.add(btnPanel, BorderLayout.EAST);

        add(scroll, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);

        // Menu: view kb, clear, export
        JMenuBar menuBar = new JMenuBar();
        JMenu menu = new JMenu("Options");
        JMenuItem viewKB = new JMenuItem("View Knowledge Base");
        viewKB.addActionListener(e -> showKnowledge());
        JMenuItem clearKB = new JMenuItem("Clear KB (careful)");
        clearKB.addActionListener(e -> {
            int confirm = JOptionPane.showConfirmDialog(this, "Delete all learned Q&A?", "Confirm",
                    JOptionPane.YES_NO_OPTION);
            if (confirm == JOptionPane.YES_OPTION) {
                knowledge.clear();
                saveKnowledge();
                appendBot("Knowledge base cleared.");
            }
        });
        JMenuItem export = new JMenuItem("Export Chat Log");
        export.addActionListener(e -> exportChatLog());
        menu.add(viewKB);
        menu.add(clearKB);
        menu.add(export);
        menuBar.add(menu);
        setJMenuBar(menuBar);
    }

    private void ask() {
        String user = inputField.getText().trim();
        if (user.isEmpty()) return;
        appendUser(user);
        inputField.setText("");

        // find answer
        String answer = findAnswer(user);
        if (answer != null) {
            appendBot(answer);
        } else {
            appendBot("I don't know the answer. Would you like to teach me?");
            int teach = JOptionPane.showConfirmDialog(this, "Teach a new answer for: \"" + user + "\"?",
                    "Teach Bot", JOptionPane.YES_NO_OPTION);
            if (teach == JOptionPane.YES_OPTION) {
                String ans = JOptionPane.showInputDialog(this, "Enter the answer for:\n" + user);
                if (ans != null && !ans.trim().isEmpty()) {
                    knowledge.put(user.toLowerCase(), ans.trim());
                    saveKnowledge(); // immediate persist
                    appendBot("Thanks! I've learned: \"" + user + "\" → \"" + ans + "\"");
                } else {
                    appendBot("Teaching cancelled or empty answer.");
                }
            } else {
                appendBot("No worries. Ask something else!");
            }
        }
    }

    private void teachFlow() {
        String q = JOptionPane.showInputDialog(this, "Enter question/prompt (example: what is java?)");
        if (q == null || q.trim().isEmpty()) {
            appendBot("Teach cancelled.");
            return;
        }
        String a = JOptionPane.showInputDialog(this, "Enter answer for:\n" + q);
        if (a == null || a.trim().isEmpty()) {
            appendBot("Teach cancelled or empty answer.");
            return;
        }
        knowledge.put(q.toLowerCase(), a.trim());
        saveKnowledge();
        appendBot("Thanks! Learned new Q&A.");
    }

    private void appendUser(String text) {
        chatArea.append("[You - " + now() + "]: " + text + "\n");
        chatArea.setCaretPosition(chatArea.getDocument().getLength());
    }

    private void appendBot(String text) {
        chatArea.append("[Bot - " + now() + "]: " + text + "\n\n");
        chatArea.setCaretPosition(chatArea.getDocument().getLength());
    }

    private String now() {
        return LocalDateTime.now().withNano(0).toString();
    }

    private String findAnswer(String question) {
        String qLower = question.toLowerCase();

        // 1) direct contains (prefer longer keys)
        List<String> keys = new ArrayList<>(knowledge.keySet());
        keys.sort((a, b) -> Integer.compare(b.length(), a.length())); // longer first
        for (String key : keys) {
            if (qLower.contains(key)) {
                return knowledge.get(key);
            }
        }

        // 2) exact match
        if (knowledge.containsKey(qLower)) return knowledge.get(qLower);

        // 3) best Levenshtein match (approximate)
        String bestKey = null;
        int bestDist = Integer.MAX_VALUE;
        for (String key : knowledge.keySet()) {
            int d = levenshteinDistance(qLower, key);
            if (d < bestDist) {
                bestDist = d;
                bestKey = key;
            }
        }

        // threshold: allow match if distance relatively small
        if (bestKey != null) {
            double similarity = 1.0 - (double) bestDist / Math.max(qLower.length(), bestKey.length());
            if (similarity >= 0.55) { // tuned threshold
                return "(approx) " + knowledge.get(bestKey);
            }
        }

        // 4) no match
        return null;
    }

    // Levenshtein distance implementation
    public static int levenshteinDistance(String a, String b) {
        int[] costs = new int[b.length() + 1];
        for (int j = 0; j < costs.length; j++) costs[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            costs[0] = i;
            int nw = i - 1;
            for (int j = 1; j <= b.length(); j++) {
                int cj = Math.min(1 + Math.min(costs[j], costs[j - 1]),
                        a.charAt(i - 1) == b.charAt(j - 1) ? nw : nw + 1);
                nw = costs[j];
                costs[j] = cj;
            }
        }
        return costs[b.length()];
    }

    private void loadKnowledge() {
        try {
            Files.createDirectories(Paths.get(DATA_DIR));
            File file = new File(KB_FILE);
            if (!file.exists()) {
                // create default knowledge
                try (PrintWriter pw = new PrintWriter(new FileWriter(file))) {
                    pw.println("hi " + DELIM + "Hello! How can I help you?");
                    pw.println("hello " + DELIM + "Hi there!");
                    pw.println("who are you " + DELIM + "I am a Mini QA Bot created in Java.");
                    pw.println("what is your name " + DELIM + "You can call me MiniChatBot.");
                    pw.println("time " + DELIM + "The current time is: " + java.time.LocalTime.now().withNano(0));
                    pw.println("date " + DELIM + "Today's date is: " + java.time.LocalDate.now());
                }
            }

            try (BufferedReader br = new BufferedReader(new FileReader(file))) {
                String line;
                while ((line = br.readLine()) != null) {
                    int idx = line.indexOf(DELIM);
                    if (idx == -1) continue;
                    String q = line.substring(0, idx).trim().toLowerCase();
                    String a = line.substring(idx + DELIM.length()).trim();
                    if (!q.isEmpty() && !a.isEmpty()) knowledge.put(q, a);
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error loading knowledge file: " + e.getMessage());
        }
    }

    private void saveKnowledge() {
        try {
            Files.createDirectories(Paths.get(DATA_DIR));
            try (PrintWriter pw = new PrintWriter(new FileWriter(KB_FILE))) {
                for (Map.Entry<String, String> en : knowledge.entrySet()) {
                    String q = en.getKey().replace("\n", " ").replace(DELIM, " ");
                    String a = en.getValue().replace("\n", " ").replace(DELIM, " ");
                    pw.println(q + " " + DELIM + " " + a);
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
            appendBot("Error saving knowledge: " + e.getMessage());
        }
    }

    private void showKnowledge() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> en : knowledge.entrySet()) {
            sb.append("Q: ").append(en.getKey()).append("\nA: ").append(en.getValue()).append("\n\n");
        }
        JTextArea ta = new JTextArea(sb.toString());
        ta.setEditable(false);
        ta.setLineWrap(true);
        ta.setWrapStyleWord(true);
        JScrollPane sp = new JScrollPane(ta);
        sp.setPreferredSize(new Dimension(600, 400));
        JOptionPane.showMessageDialog(this, sp, "Knowledge Base", JOptionPane.INFORMATION_MESSAGE);
    }

    private void exportChatLog() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Save chat log");
        int rc = chooser.showSaveDialog(this);
        if (rc == JFileChooser.APPROVE_OPTION) {
            File f = chooser.getSelectedFile();
            try (PrintWriter pw = new PrintWriter(new FileWriter(f))) {
                pw.println(chatArea.getText());
                appendBot("Chat log exported to: " + f.getAbsolutePath());
            } catch (IOException e) {
                appendBot("Failed to export chat log: " + e.getMessage());
            }
        }
    }

    private String lastBotMessage() {
        String text = chatArea.getText();
        // find last "[Bot -"
        int idx = text.lastIndexOf("[Bot -");
        if (idx == -1) return null;
        int end = text.indexOf("\n\n", idx);
        if (end == -1) end = text.length();
        String block = text.substring(idx, end);
        // remove prefix
        int colon = block.indexOf("]:");
        if (colon != -1) return block.substring(colon + 2).trim();
        return block;
    }

    // Simple TTS hook (requires FreeTTS library on classpath)
    private void speakText(String text) {
        appendBot("Attempting to speak (requires FreeTTS).");
        try {
            // If FreeTTS JAR is added, un-comment the code below.
            // For now we just show instructions.
            /*
            com.sun.speech.freetts.VoiceManager vm = com.sun.speech.freetts.VoiceManager.getInstance();
            com.sun.speech.freetts.Voice voice = vm.getVoice("kevin16");
            if (voice == null) throw new RuntimeException("Voice not found");
            voice.allocate();
            voice.speak(text);
            voice.deallocate();
            */
            appendBot("TTS not enabled. To enable, add FreeTTS jar and un-comment TTS code in source.");
        } catch (Exception e) {
            appendBot("TTS error: " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            ChatBotGUI gui = new ChatBotGUI();
            gui.setVisible(true);
        });
    }
}
