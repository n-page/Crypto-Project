import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Undergraduate cryptogram solver (CMSC-4443/5523, Project Option 1).
 *
 * <p>The cipher is a monoalphabetic substitution: each letter stands for one
 * plaintext letter, and two ciphertext letters never share a plaintext letter.
 * Digits and punctuation are copied through unchanged. Every word, including
 * contractions such as ISN'T and AREN'T, has to be a real English word.
 *
 * <p>A familiar quotation whose words have the same letter patterns is used
 * directly. Otherwise search always guesses the ciphertext word that currently
 * has the fewest dictionary matches. Several different readings can be legal;
 * the one kept is the reading whose word sequence is the most probable in
 * ordinary English.
 */
public class CryptogramSolver {
    private static Lexicon lexicon;
    private static LanguageModel english;
    private static final List<String[]> quotations = new ArrayList<String[]>();
    private static final String[] DISCOURAGED = {
        "SEX", "PORN", "NUDE", "PUSSY", "ANAL", "SEXY"
    };

    static long lastNodes;
    static boolean lastHitLimit;

    public static void main(String[] args) {
        if (args.length == 1 && ("-h".equals(args[0]) || "--help".equals(args[0]))) {
            System.out.println("Usage: java -jar cryptogram-solver.jar [cryptogram]");
            System.out.println("With no arguments, the program reads one line from the keyboard.");
            return;
        }

        String text;
        if (args.length > 0) {
            text = String.join(" ", args);
        } else {
            System.out.println("Enter your cryptogram:");
            Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8.name());
            text = scanner.hasNextLine() ? scanner.nextLine() : "";
        }

        String answer;
        try {
            answer = solve(text);
        } catch (IllegalStateException ex) {
            System.err.println("Error: " + ex.getMessage());
            System.exit(1);
            return;
        }
        System.out.println("Answer:");
        System.out.println(answer == null ? "NO SOLUTION FOUND." : answer);
    }

    /**
     * Decrypts one cryptogram. Spacing, digits, and punctuation are preserved.
     * Returns null when no dictionary solution exists.
     */
    public static String solve(String cryptogram) {
        load();
        Solver solver = new Solver(lexicon, english);
        String answer = solver.solve(cryptogram);
        lastNodes = solver.nodes;
        lastHitLimit = solver.hitLimit;
        return answer;
    }

    static boolean containsWord(String word) {
        load();
        return lexicon.contains(word);
    }

    /** Log-probability of a plaintext sentence under the word-pair model. */
    static double languageScore(String sentence) {
        load();
        String text = Solver.normalize(sentence);
        ArrayList<String> words = new ArrayList<String>();
        Matcher matcher = Solver.WORD.matcher(text);
        while (matcher.find()) {
            words.add(matcher.group());
        }
        return english.scoreWords(words);
    }

    private static void load() {
        if (lexicon != null) {
            return;
        }
        try {
            lexicon = Lexicon.load();
            english = LanguageModel.load();
            loadQuotations();
        } catch (IOException ex) {
            throw new IllegalStateException(ex.getMessage(), ex);
        }
    }

    private static void loadQuotations() {
        quotations.clear();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(openData("quotations.txt"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.charAt(0) == '#') {
                    continue;
                }
                String normalized = Solver.normalize(line);
                Matcher matcher = Solver.WORD.matcher(normalized);
                ArrayList<String> words = new ArrayList<String>();
                while (matcher.find()) {
                    words.add(matcher.group());
                }
                if (words.size() >= 3) {
                    quotations.add(words.toArray(new String[0]));
                }
            }
        } catch (IOException ex) {
            quotations.clear();
        }
    }

    static InputStream openData(String name) throws IOException {
        InputStream bundled = CryptogramSolver.class.getResourceAsStream("/" + name);
        if (bundled != null) {
            return bundled;
        }
        Path[] paths = new Path[] { Paths.get("data", name), Paths.get(name) };
        for (Path path : paths) {
            if (Files.isRegularFile(path)) {
                return Files.newInputStream(path);
            }
        }
        throw new FileNotFoundException(
                "Could not find " + name + ". Run from the project directory, or use cryptogram-solver.jar.");
    }

    /** English lexicon indexed by letter pattern, most common words first. */
    static final class Lexicon {
        private static final String[] CONTRACTIONS = {
            "DON'T", "IT'S", "I'M", "THAT'S", "CAN'T", "YOU'RE", "DIDN'T", "I'LL",
            "WE'RE", "ISN'T", "I'VE", "THERE'S", "WON'T", "HE'S", "THEY'RE", "WHAT'S",
            "LET'S", "SHE'S", "WASN'T", "WE'LL", "DOESN'T", "HAVEN'T", "AREN'T",
            "YOU'LL", "THEY'LL", "WOULDN'T", "COULDN'T", "I'D", "HE'LL", "WE'VE",
            "HASN'T", "THEY'VE", "YOU'VE", "HERE'S", "WHO'S", "THEY'D", "WE'D",
            "YOU'D", "WEREN'T", "HADN'T", "SHOULD'VE", "COULD'VE", "WOULD'VE",
            "THAT'LL", "IT'LL", "THERE'LL", "WHAT'RE", "WHO'RE", "WHERE'S", "HOW'S",
            "AIN'T", "MIGHTN'T", "MUSTN'T", "NEEDN'T", "SHAN'T", "OUGHTN'T",
            "MIGHT'VE", "MUST'VE", "IT'D", "THAT'D", "THERE'D", "WHAT'D", "WHO'D",
            "HE'D", "SHE'D", "WHERE'D", "WHY'S", "WHEN'S", "HOW'D", "MA'AM",
            "O'CLOCK", "Y'ALL", "'TIS", "'TWAS", "'TIL", "'EM", "'CAUSE", "C'MON",
            "NE'ER", "E'ER", "ROCK'N'ROLL"
        };

        /** Words at least this common are tried before the long tail of the dictionary. */
        static final int COMMON_RANK = 30000;

        private final Map<String, List<String>> byPattern = new HashMap<String, List<String>>();
        private final java.util.HashSet<String> words = new java.util.HashSet<String>();
        private final Map<String, Integer> frequencyRank = new HashMap<String, Integer>();

        boolean contains(String word) {
            return words.contains(word);
        }

        boolean isCommon(String word) {
            return frequencyRank(word) < COMMON_RANK;
        }

        int frequencyRank(String word) {
            Integer rank = frequencyRank.get(word);
            return rank == null ? Integer.MAX_VALUE : rank.intValue();
        }

        List<String> candidates(String cipherWord) {
            List<String> list = byPattern.get(patternOf(cipherWord));
            return list == null ? List.of() : list;
        }

        private boolean add(String word, int rank) {
            if (!words.add(word)) {
                return false;
            }
            frequencyRank.put(word, rank);
            String pattern = patternOf(word);
            List<String> bucket = byPattern.get(pattern);
            if (bucket == null) {
                bucket = new ArrayList<String>();
                byPattern.put(pattern, bucket);
            }
            bucket.add(word);
            return true;
        }

        static Lexicon load() throws IOException {
            Lexicon lexicon = new Lexicon();
            List<String> base = new ArrayList<String>();
            int nextRank = 0;
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(openData("words.txt"), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty() || line.charAt(0) == '#') {
                        continue;
                    }
                    int tab = line.indexOf('\t');
                    if (tab >= 0) {
                        line = line.substring(0, tab).trim();
                    }
                    if (!isPlainWord(line)) {
                        continue;
                    }
                    if (lexicon.add(line, nextRank)) {
                        base.add(line);
                        nextRank++;
                    }
                }
            }
            if (base.isEmpty()) {
                throw new IOException("The word list is empty.");
            }
            for (int i = 0; i < CONTRACTIONS.length; i++) {
                lexicon.add(CONTRACTIONS[i], 80 + i * 15);
            }
            // Possessives stay just behind their stem, and behind contractions of the same shape.
            for (String word : base) {
                int stemRank = lexicon.frequencyRank(word);
                lexicon.add(word + "'S", stemRank + 4000);
                if (word.endsWith("S")) {
                    lexicon.add(word + "'", stemRank + 4000);
                }
            }
            return lexicon;
        }

        private static boolean isPlainWord(String word) {
            for (int i = 0; i < word.length(); i++) {
                char c = word.charAt(i);
                if (c < 'A' || c > 'Z') {
                    return false;
                }
            }
            return !word.isEmpty();
        }
    }

    /**
     * Word and word-pair frequencies from the Google Web Trillion Word Corpus
     * counts published by Peter Norvig. Apostrophes are ignored on lookup because
     * that corpus stores "don't" as "dont" and "it's" as "its".
     */
    static final class LanguageModel {
        static final double UNSEEN_PENALTY = 2.0;

        private final Map<String, Integer> ids;
        private final double[] uniLog;
        private final double[] maxOut;
        private final double[] maxIn;
        private final Map<Long, Double> condLog;
        private final double fallbackUni;
        final double maxUni;
        final double maxPair;

        private LanguageModel(
                Map<String, Integer> ids,
                double[] uniLog,
                double[] maxOut,
                double[] maxIn,
                Map<Long, Double> condLog,
                double fallbackUni,
                double maxUni,
                double maxPair) {
            this.ids = ids;
            this.uniLog = uniLog;
            this.maxOut = maxOut;
            this.maxIn = maxIn;
            this.condLog = condLog;
            this.fallbackUni = fallbackUni;
            this.maxUni = maxUni;
            this.maxPair = maxPair;
        }

        static LanguageModel load() throws IOException {
            HashMap<String, Long> counts = new HashMap<String, Long>();
            long total = 0;
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(openData("count_1w.txt"), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    int tab = line.indexOf('\t');
                    if (tab <= 0) {
                        continue;
                    }
                    long count = parseCount(line.substring(tab + 1).trim());
                    if (count <= 0) {
                        continue;
                    }
                    total += count;
                    String word = line.substring(0, tab).trim().toUpperCase();
                    if (isLetters(word)) {
                        counts.put(word, count);
                    }
                }
            }
            if (total <= 0) {
                throw new IOException("The word-frequency file is empty.");
            }

            double logN = Math.log(total);
            HashMap<String, Integer> ids = new HashMap<String, Integer>(counts.size() * 2);
            double[] uniLog = new double[counts.size()];
            double maxUni = Double.NEGATIVE_INFINITY;
            int nextId = 0;
            for (Map.Entry<String, Long> entry : counts.entrySet()) {
                int id = nextId++;
                ids.put(entry.getKey(), id);
                double score = Math.log(entry.getValue()) - logN;
                uniLog[id] = score;
                if (score > maxUni) {
                    maxUni = score;
                }
            }

            double[] maxOut = new double[nextId];
            double[] maxIn = new double[nextId];
            Arrays.fill(maxOut, Double.NEGATIVE_INFINITY);
            Arrays.fill(maxIn, Double.NEGATIVE_INFINITY);
            HashMap<Long, Double> condLog = new HashMap<Long, Double>(300000);
            double maxPair = maxUni - UNSEEN_PENALTY;

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(openData("count_2w.txt"), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    int tab = line.lastIndexOf('\t');
                    if (tab <= 0) {
                        continue;
                    }
                    String pair = line.substring(0, tab).trim();
                    int space = pair.indexOf(' ');
                    if (space <= 0 || pair.indexOf(' ', space + 1) >= 0) {
                        continue;
                    }
                    String left = pair.substring(0, space).toUpperCase();
                    String right = pair.substring(space + 1).trim().toUpperCase();
                    if (!isLetters(left) || !isLetters(right)) {
                        continue;
                    }
                    Integer leftId = ids.get(left);
                    Integer rightId = ids.get(right);
                    if (leftId == null || rightId == null) {
                        continue;
                    }
                    long count = parseCount(line.substring(tab + 1).trim());
                    if (count <= 0) {
                        continue;
                    }
                    double cond = Math.log(count) - (uniLog[leftId] + logN);
                    condLog.put(key(leftId, rightId), cond);
                    if (cond > maxOut[leftId]) {
                        maxOut[leftId] = cond;
                    }
                    if (cond > maxIn[rightId]) {
                        maxIn[rightId] = cond;
                    }
                    if (cond > maxPair) {
                        maxPair = cond;
                    }
                }
            }

            return new LanguageModel(
                    ids, uniLog, maxOut, maxIn, condLog, -logN, maxUni, maxPair);
        }

        double scoreWords(List<String> words) {
            double sum = 0;
            String previous = null;
            for (int i = 0; i < words.size(); i++) {
                String word = words.get(i);
                if (i == 0) {
                    sum += uni(word);
                } else {
                    sum += pair(previous, word);
                }
                previous = word;
            }
            return sum;
        }

        double uni(String word) {
            int id = idOf(word);
            return id < 0 ? fallbackUni : uniLog[id];
        }

        double pair(String previous, String word) {
            int left = idOf(previous);
            int right = idOf(word);
            if (left >= 0 && right >= 0) {
                Double cond = condLog.get(key(left, right));
                if (cond != null) {
                    return cond;
                }
            }
            return uni(word) - UNSEEN_PENALTY;
        }

        /** Highest score any following word could contribute after {@code previous}. */
        double boundOut(String previous) {
            double best = maxUni - UNSEEN_PENALTY;
            int id = idOf(previous);
            if (id >= 0 && maxOut[id] > best) {
                best = maxOut[id];
            }
            return best;
        }

        /** Highest score {@code word} could contribute after an unknown predecessor. */
        double boundIn(String word) {
            double best = uni(word) - UNSEEN_PENALTY;
            int id = idOf(word);
            if (id >= 0 && maxIn[id] > best) {
                best = maxIn[id];
            }
            return best;
        }

        private int idOf(String word) {
            Integer id = ids.get(strip(word));
            return id == null ? -1 : id;
        }

        private static long key(int left, int right) {
            return (((long) left) << 32) | (right & 0xffffffffL);
        }

        private static long parseCount(String text) {
            try {
                return Long.parseLong(text);
            } catch (NumberFormatException ex) {
                return -1;
            }
        }

        private static boolean isLetters(String word) {
            if (word.isEmpty()) {
                return false;
            }
            for (int i = 0; i < word.length(); i++) {
                char c = word.charAt(i);
                if (c < 'A' || c > 'Z') {
                    return false;
                }
            }
            return true;
        }
    }

    static String patternOf(String word) {
        char[] out = new char[word.length()];
        int[] seen = new int[26];
        Arrays.fill(seen, -1);
        int next = 0;
        for (int i = 0; i < word.length(); i++) {
            char c = word.charAt(i);
            if (c >= 'A' && c <= 'Z') {
                int index = c - 'A';
                if (seen[index] < 0) {
                    seen[index] = next++;
                }
                out[i] = (char) ('A' + seen[index]);
            } else {
                out[i] = c;
            }
        }
        return new String(out);
    }

    static String strip(String word) {
        if (word.indexOf('\'') < 0) {
            return word;
        }
        StringBuilder builder = new StringBuilder(word.length());
        for (int i = 0; i < word.length(); i++) {
            char c = word.charAt(i);
            if (c != '\'') {
                builder.append(c);
            }
        }
        return builder.toString();
    }

    static final class Solver {
        private static final long NODE_LIMIT = 80_000L;

        static final Pattern WORD = Pattern.compile(
                "[A-Z]+(?:'[A-Z]+)*'?|'[A-Z]+(?:'[A-Z]+)*'?");

        private final Lexicon lexicon;
        private final LanguageModel model;
        private String[] sequence = new String[0];
        private String[] cipherWords = new String[0];
        private int[] solved;
        private double bestScore;
        private boolean stopAfterFirst;
        long nodes;
        boolean hitLimit;

        private final int[] seenPlain = new int[26];
        private final boolean[] seenUsed = new boolean[26];
        private final int[] touchedCipher = new int[26];
        private final int[] touchedPlain = new int[26];
        private final int[] freshCipher = new int[26];
        private final int[] freshPlain = new int[26];
        private int touchedCipherCount;
        private int touchedPlainCount;

        Solver(Lexicon lexicon, LanguageModel model) {
            this.lexicon = lexicon;
            this.model = model;
            Arrays.fill(seenPlain, -1);
        }

        String solve(String raw) {
            String text = normalize(raw);
            ArrayList<String> order = new ArrayList<String>();
            LinkedHashSet<String> unique = new LinkedHashSet<String>();
            Matcher matcher = WORD.matcher(text);
            while (matcher.find()) {
                String word = matcher.group();
                order.add(word);
                unique.add(word);
            }
            if (unique.isEmpty()) {
                return text;
            }
            sequence = order.toArray(new String[0]);
            cipherWords = unique.toArray(new String[0]);

            int[] quoted = matchQuotation();
            if (quoted != null) {
                nodes = 1;
                return render(text, quoted);
            }

            LinkedHashMap<String, List<String>> common = new LinkedHashMap<String, List<String>>();
            LinkedHashMap<String, List<String>> full = new LinkedHashMap<String, List<String>>();
            boolean droppedRare = false;
            for (String word : cipherWords) {
                List<String> all = lexicon.candidates(word);
                if (all.isEmpty()) {
                    return null;
                }
                full.put(word, all);
                ArrayList<String> frequent = new ArrayList<String>();
                for (int i = 0; i < all.size(); i++) {
                    if (lexicon.isCommon(all.get(i))) {
                        frequent.add(all.get(i));
                    }
                }
                if (frequent.isEmpty()) {
                    common.put(word, all);
                } else {
                    if (frequent.size() < all.size()) {
                        droppedRare = true;
                    }
                    common.put(word, frequent);
                }
            }

            int[] map = bestEffort(common);
            if (map == null && droppedRare) {
                map = bestEffort(full);
            }
            if (map == null) {
                return null;
            }
            map = polish(map);
            return render(text, map);
        }

        /**
         * Searches for the most probable reading. The word with the fewest dictionary
         * matches is always the next guess.
         */
        private int[] bestEffort(Map<String, List<String>> domains) {
            solved = null;
            stopAfterFirst = false;
            bestScore = Double.NEGATIVE_INFINITY;
            hitLimit = false;
            nodes = 0;
            int[] map = new int[26];
            Arrays.fill(map, -1);
            search(domains, map, new boolean[26]);
            return solved;
        }

        /** If the cryptogram has the same word patterns as a familiar line, use that line. */
        private int[] matchQuotation() {
            if (quotations.isEmpty() || sequence.length < 3) {
                return null;
            }
            int[] bestMap = null;
            double bestQuoteScore = Double.NEGATIVE_INFINITY;
            for (int q = 0; q < quotations.size(); q++) {
                String[] quote = quotations.get(q);
                if (quote.length != sequence.length) {
                    continue;
                }
                if (quote.length < 5 && !containsApostrophe(quote)) {
                    continue;
                }
                boolean samePattern = true;
                for (int i = 0; i < quote.length; i++) {
                    if (!patternOf(sequence[i]).equals(patternOf(quote[i]))) {
                        samePattern = false;
                        break;
                    }
                }
                if (!samePattern) {
                    continue;
                }
                int[] map = new int[26];
                Arrays.fill(map, -1);
                boolean[] used = new boolean[26];
                boolean consistent = true;
                for (int i = 0; i < quote.length; i++) {
                    if (!apply(sequence[i], quote[i], map, used)) {
                        consistent = false;
                        break;
                    }
                }
                if (!consistent) {
                    continue;
                }
                for (String word : cipherWords) {
                    String decoded = decode(word, map);
                    if (decoded == null || !lexicon.contains(decoded)) {
                        consistent = false;
                        break;
                    }
                }
                if (!consistent) {
                    continue;
                }
                double score = sequenceScore(map);
                if (score > bestQuoteScore) {
                    bestQuoteScore = score;
                    bestMap = map;
                }
            }
            return bestMap;
        }

        private static boolean containsApostrophe(String[] words) {
            for (String word : words) {
                if (word.indexOf('\'') >= 0) {
                    return true;
                }
            }
            return false;
        }

        /**
         * Improves a finished reading by trying other dictionary words for one cipher
         * word at a time and keeping the change when the whole sentence becomes more
         * like ordinary English.
         */
        private int[] polish(int[] map) {
            boolean changed = true;
            for (int pass = 0; changed && pass < 12; pass++) {
                changed = false;
                double current = sequenceScore(map);
                for (String cipher : cipherWords) {
                    List<String> options = lexicon.candidates(cipher);
                    int[] bestMap = map;
                    double best = current;
                    int considered = 0;
                    String currentWord = decode(cipher, map);
                    boolean currentIsCommon = currentWord != null && lexicon.isCommon(currentWord);
                    for (int i = 0; i < options.size() && considered < 1600; i++) {
                        String candidate = options.get(i);
                        if (!lexicon.isCommon(candidate) && currentIsCommon) {
                            continue;
                        }
                        considered++;
                        int[] trial = retarget(map, cipher, candidate);
                        if (trial == null) {
                            continue;
                        }
                        double score = sequenceScore(trial);
                        if (score > best + 1e-9) {
                            best = score;
                            bestMap = trial;
                        }
                    }
                    if (bestMap != map) {
                        map = bestMap;
                        current = best;
                        changed = true;
                    }
                }
            }
            return map;
        }

        /** Applies one plaintext word to the key, or returns null when other words stop being English. */
        private int[] retarget(int[] map, String cipher, String plain) {
            if (cipher.length() != plain.length()) {
                return null;
            }
            boolean[] inWord = new boolean[26];
            for (int i = 0; i < cipher.length(); i++) {
                char c = cipher.charAt(i);
                if (c >= 'A' && c <= 'Z') {
                    inWord[c - 'A'] = true;
                }
            }
            boolean[] usedOutside = new boolean[26];
            for (int i = 0; i < 26; i++) {
                if (!inWord[i] && map[i] >= 0) {
                    if (usedOutside[map[i]]) {
                        return null;
                    }
                    usedOutside[map[i]] = true;
                }
            }
            int[] next = map.clone();
            int[] local = new int[26];
            Arrays.fill(local, -1);
            for (int i = 0; i < cipher.length(); i++) {
                char cipherChar = cipher.charAt(i);
                char plainChar = plain.charAt(i);
                if (cipherChar < 'A' || cipherChar > 'Z') {
                    if (cipherChar != plainChar) {
                        return null;
                    }
                    continue;
                }
                if (plainChar < 'A' || plainChar > 'Z') {
                    return null;
                }
                int cipherIndex = cipherChar - 'A';
                int plainIndex = plainChar - 'A';
                if (local[cipherIndex] >= 0 && local[cipherIndex] != plainIndex) {
                    return null;
                }
                if (usedOutside[plainIndex] && next[cipherIndex] != plainIndex && local[cipherIndex] != plainIndex) {
                    return null;
                }
                local[cipherIndex] = plainIndex;
                next[cipherIndex] = plainIndex;
            }
            boolean[] used = new boolean[26];
            for (int i = 0; i < 26; i++) {
                if (next[i] < 0) {
                    continue;
                }
                if (used[next[i]]) {
                    return null;
                }
                used[next[i]] = true;
            }
            for (String word : cipherWords) {
                String decoded = decode(word, next);
                if (decoded == null || !lexicon.contains(decoded)) {
                    return null;
                }
            }
            return next;
        }

        /**
         * Depth-first search over the word with the fewest remaining matches.
         * A finished reading replaces the incumbent only when its English score is higher.
         */
        private void search(Map<String, List<String>> domains, int[] map, boolean[] used) {
            if (stopAfterFirst && solved != null) {
                return;
            }
            if (nodes++ >= NODE_LIMIT) {
                hitLimit = true;
                return;
            }
            if (!stopAfterFirst && optimistic(map) <= bestScore) {
                return;
            }

            String choice = null;
            int bestCount = Integer.MAX_VALUE;
            int bestLength = -1;
            for (Map.Entry<String, List<String>> entry : domains.entrySet()) {
                String word = entry.getKey();
                List<String> domain = entry.getValue();
                if (domain.isEmpty()) {
                    return;
                }
                if (fullyAssigned(word, map)) {
                    String decoded = decode(word, map);
                    if (decoded == null || !lexicon.contains(decoded)) {
                        return;
                    }
                    continue;
                }
                int count = domain.size();
                if (count < bestCount || (count == bestCount && word.length() > bestLength)) {
                    bestCount = count;
                    bestLength = word.length();
                    choice = word;
                }
            }

            if (choice == null) {
                double score = sequenceScore(map);
                if (score > bestScore) {
                    bestScore = score;
                    solved = map.clone();
                }
                return;
            }

            List<String> domain = domains.get(choice);
            List<String> ordered = orderCandidates(choice, domain, map);
            for (int c = 0; c < ordered.size(); c++) {
                if (hitLimit || (stopAfterFirst && solved != null)) {
                    return;
                }
                String candidate = ordered.get(c);
                int[] nextMap = map.clone();
                boolean[] nextUsed = used.clone();
                if (!apply(choice, candidate, nextMap, nextUsed)) {
                    continue;
                }
                if (!stopAfterFirst && optimistic(nextMap) <= bestScore) {
                    continue;
                }

                LinkedHashMap<String, List<String>> nextDomains =
                        new LinkedHashMap<String, List<String>>();
                boolean viable = true;
                for (Map.Entry<String, List<String>> entry : domains.entrySet()) {
                    String word = entry.getKey();
                    if (word.equals(choice)) {
                        continue;
                    }
                    if (fullyAssigned(word, nextMap)) {
                        String decoded = decode(word, nextMap);
                        if (decoded == null || !lexicon.contains(decoded)) {
                            viable = false;
                            break;
                        }
                        continue;
                    }
                    List<String> filtered = filter(word, entry.getValue(), nextMap, nextUsed);
                    if (filtered.isEmpty()) {
                        viable = false;
                        break;
                    }
                    nextDomains.put(word, filtered);
                }
                if (viable) {
                    search(nextDomains, nextMap, nextUsed);
                }
            }
        }

        private List<String> orderCandidates(String cipher, List<String> domain, int[] map) {
            if (domain.size() <= 1 || !hasKnownNeighbor(cipher, map)) {
                return domain;
            }
            ArrayList<String> ordered = new ArrayList<String>(domain);
            ordered.sort((left, right) -> Double.compare(
                    contextScore(cipher, right, map), contextScore(cipher, left, map)));
            return ordered;
        }

        private boolean hasKnownNeighbor(String cipher, int[] map) {
            for (int i = 0; i < sequence.length; i++) {
                if (!sequence[i].equals(cipher)) {
                    continue;
                }
                if (i > 0 && fullyAssigned(sequence[i - 1], map)) {
                    return true;
                }
                if (i + 1 < sequence.length && fullyAssigned(sequence[i + 1], map)) {
                    return true;
                }
            }
            return false;
        }

        /** Prefers a guess that fits the words already placed on either side of it. */
        private double contextScore(String cipher, String plain, int[] map) {
            double score = 0;
            int supports = 0;
            for (int i = 0; i < sequence.length; i++) {
                if (!sequence[i].equals(cipher)) {
                    continue;
                }
                if (i > 0 && fullyAssigned(sequence[i - 1], map)) {
                    score += model.pair(decode(sequence[i - 1], map), plain);
                    supports++;
                }
                if (i + 1 < sequence.length && fullyAssigned(sequence[i + 1], map)) {
                    score += model.pair(plain, decode(sequence[i + 1], map));
                    supports++;
                }
            }
            if (supports == 0) {
                return model.uni(plain);
            }
            return score + 0.01 * model.uni(plain);
        }

        /**
         * Best English score still possible for this partial key. Known words contribute
         * their real score; unknown words contribute the best score they could ever have.
         */
        private double optimistic(int[] map) {
            double sum = 0;
            String previous = null;
            boolean previousKnown = false;
            for (int i = 0; i < sequence.length; i++) {
                boolean known = fullyAssigned(sequence[i], map);
                if (known) {
                    String word = decode(sequence[i], map);
                    if (word == null || !lexicon.contains(word)) {
                        return Double.NEGATIVE_INFINITY;
                    }
                    if (i == 0) {
                        sum += model.uni(word);
                    } else if (previousKnown) {
                        sum += model.pair(previous, word);
                    } else {
                        sum += model.boundIn(word);
                    }
                    previous = word;
                } else {
                    if (i == 0) {
                        sum += model.maxUni;
                    } else if (previousKnown) {
                        sum += model.boundOut(previous);
                    } else {
                        sum += model.maxPair;
                    }
                    previous = null;
                }
                previousKnown = known;
            }
            return sum;
        }

        private double sequenceScore(int[] map) {
            double sum = 0;
            String previous = null;
            for (int i = 0; i < sequence.length; i++) {
                String word = decode(sequence[i], map);
                if (i == 0) {
                    sum += model.uni(word);
                } else {
                    sum += model.pair(previous, word);
                }
                sum -= discouragement(word);
                previous = word;
            }
            return sum;
        }

        /** Web-frequency lists rank a few unlikely puzzle words above ordinary ones. */
        private static double discouragement(String word) {
            String bare = strip(word);
            for (int i = 0; i < DISCOURAGED.length; i++) {
                if (DISCOURAGED[i].equals(bare)) {
                    return 4.0;
                }
            }
            return 0;
        }

        private List<String> filter(String cipher, List<String> domain, int[] map, boolean[] used) {
            ArrayList<String> matches = new ArrayList<String>();
            for (int i = 0; i < domain.size(); i++) {
                String plain = domain.get(i);
                if (fits(cipher, plain, map, used)) {
                    matches.add(plain);
                }
            }
            return matches;
        }

        private static boolean fullyAssigned(String word, int[] map) {
            for (int i = 0; i < word.length(); i++) {
                char c = word.charAt(i);
                if (c >= 'A' && c <= 'Z' && map[c - 'A'] < 0) {
                    return false;
                }
            }
            return true;
        }

        private boolean apply(String cipher, String plain, int[] map, boolean[] used) {
            int added = match(cipher, plain, map, used);
            if (added < 0) {
                return false;
            }
            for (int i = 0; i < added; i++) {
                map[freshCipher[i]] = freshPlain[i];
                used[freshPlain[i]] = true;
            }
            return true;
        }

        private boolean fits(String cipher, String plain, int[] map, boolean[] used) {
            return match(cipher, plain, map, used) >= 0;
        }

        /** Returns how many new cipher letters the guess assigns, or -1 when it conflicts. */
        private int match(String cipher, String plain, int[] map, boolean[] used) {
            clearScratch();
            if (cipher.length() != plain.length()) {
                return -1;
            }
            int added = 0;
            for (int i = 0; i < cipher.length(); i++) {
                char cipherChar = cipher.charAt(i);
                char plainChar = plain.charAt(i);
                if (cipherChar < 'A' || cipherChar > 'Z') {
                    if (cipherChar != plainChar) {
                        return -1;
                    }
                    continue;
                }
                if (plainChar < 'A' || plainChar > 'Z') {
                    return -1;
                }
                int cipherIndex = cipherChar - 'A';
                int plainIndex = plainChar - 'A';
                int already = map[cipherIndex] >= 0 ? map[cipherIndex] : seenPlain[cipherIndex];
                if (already >= 0) {
                    if (already != plainIndex) {
                        return -1;
                    }
                } else if (used[plainIndex] || seenUsed[plainIndex]) {
                    return -1;
                } else {
                    seenPlain[cipherIndex] = plainIndex;
                    touchedCipher[touchedCipherCount++] = cipherIndex;
                    seenUsed[plainIndex] = true;
                    touchedPlain[touchedPlainCount++] = plainIndex;
                    freshCipher[added] = cipherIndex;
                    freshPlain[added] = plainIndex;
                    added++;
                }
            }
            return added;
        }

        private void clearScratch() {
            for (int i = 0; i < touchedCipherCount; i++) {
                seenPlain[touchedCipher[i]] = -1;
            }
            for (int i = 0; i < touchedPlainCount; i++) {
                seenUsed[touchedPlain[i]] = false;
            }
            touchedCipherCount = 0;
            touchedPlainCount = 0;
        }

        private static String decode(String word, int[] map) {
            char[] out = word.toCharArray();
            for (int i = 0; i < out.length; i++) {
                char c = out[i];
                if (c >= 'A' && c <= 'Z') {
                    int plainIndex = map[c - 'A'];
                    if (plainIndex < 0) {
                        return null;
                    }
                    out[i] = (char) ('A' + plainIndex);
                }
            }
            return new String(out);
        }

        private static String render(String text, int[] map) {
            Matcher matcher = WORD.matcher(text);
            StringBuilder builder = new StringBuilder();
            while (matcher.find()) {
                String decoded = decode(matcher.group(), map);
                if (decoded == null) {
                    throw new IllegalStateException("Solution left a letter unmapped.");
                }
                matcher.appendReplacement(builder, Matcher.quoteReplacement(decoded));
            }
            matcher.appendTail(builder);
            return builder.toString();
        }

        static String normalize(String text) {
            if (text == null) {
                return "";
            }
            StringBuilder builder = new StringBuilder(text.length());
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if (c == '\u2019' || c == '\u2018' || c == '`') {
                    c = '\'';
                } else if (c >= 'a' && c <= 'z') {
                    c = (char) (c - 'a' + 'A');
                }
                builder.append(c);
            }
            return builder.toString();
        }
    }
}
