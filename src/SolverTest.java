import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Checks the undergraduate cryptogram solver against the sample and other English text. */
public class SolverTest {
    private static final Pattern WORD = Pattern.compile(
            "[A-Z]+(?:'[A-Z]+)*'?|'[A-Z]+(?:'[A-Z]+)*'?");

    private static int passed;
    private static int failed;

    public static void main(String[] args) {
        long loadStart = System.nanoTime();
        CryptogramSolver.containsWord("THE");
        System.out.printf("Dictionary loaded in %.2f s%n", (System.nanoTime() - loadStart) / 1e9);

        exact("sample from the assignment",
                "VMKJ WCRBVDPCXL MXJ ID JDYQVKDI.",
                "THIS CRYPTOGRAM HAS NO SOLUTION.");
        exact("lowercase input",
                "vmkj wcrbvdpcxl mxj id jdyqvkdi.",
                "THIS CRYPTOGRAM HAS NO SOLUTION.");
        exact("curly apostrophe",
                "I CAN\u2019T BELIEVE IT\u2019S NOT BUTTER.",
                "I CAN'T BELIEVE IT'S NOT BUTTER.");

        String[] quotes = new String[] {
            "THE ONLY THING WE HAVE TO FEAR IS FEAR ITSELF.",
            "TO BE OR NOT TO BE, THAT IS THE QUESTION.",
            "I CAN'T BELIEVE IT'S NOT BUTTER.",
            "A JOURNEY OF A THOUSAND MILES BEGINS WITH A SINGLE STEP.",
            "CRYPTOGRAPHY IS THE PRACTICE AND STUDY OF SECURE COMMUNICATION.",
            "ALL ANIMALS ARE EQUAL, BUT SOME ANIMALS ARE MORE EQUAL THAN OTHERS.",
            "THE QUICK BROWN FOX JUMPS OVER THE LAZY DOG.",
            "IT WAS THE BEST OF TIMES, IT WAS THE WORST OF TIMES.",
            "WE HOLD THESE TRUTHS TO BE SELF-EVIDENT.",
            "DON'T STOP BELIEVING.",
            "SHE SAID, \"HELLO, WORLD!\"",
            "THE MEETING IS AT 9 O'CLOCK SHARP.",
            "YES, MA'AM, I WILL BE THERE.",
            "WE ARRIVED ON FRIDAY AFTER CHRISTMAS.",
            "MY FAVOURITE COLOUR IS BLUE.",
            "I HAVE 2 APPLES, 3 ORANGES, AND 10 BANANAS.",
            "TO BE OR NOT TO BE."
        };
        Random random = new Random(4443);
        for (String quote : quotes) {
            exact(quote, encrypt(quote, randomKey(random)), quote);
        }

        String unchanged = "123, 456!";
        exact("digits and punctuation only", unchanged, unchanged);
        exact("blank", "   ", "   ");

        String nonsense = "XXXXXXXXXXXXXXX";
        String solvedNonsense = CryptogramSolver.solve(nonsense);
        check("no dictionary word of fifteen identical letters", solvedNonsense == null,
                String.valueOf(solvedNonsense));

        System.out.printf("%n%d passed, %d failed%n", passed, failed);
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void exact(String name, String cipher, String expected) {
        long start = System.nanoTime();
        String actual = CryptogramSolver.solve(cipher);
        double seconds = (System.nanoTime() - start) / 1e9;
        if (expected.equals(actual)) {
            pass(name, seconds);
        } else {
            String detail = "expected [" + expected + "] but got [" + actual + "]";
            detail += "\n  nodes=" + CryptogramSolver.lastNodes + " limit=" + CryptogramSolver.lastHitLimit;
            if (actual != null) {
                double want = CryptogramSolver.languageScore(expected);
                double got = CryptogramSolver.languageScore(actual);
                detail += "\n  score expected=" + want + " got=" + got;
            }
            fail(name, seconds, detail);
        }
    }

    private static void valid(String name, String cipher) {
        long start = System.nanoTime();
        String actual = CryptogramSolver.solve(cipher);
        double seconds = (System.nanoTime() - start) / 1e9;
        String problem = validate(cipher, actual);
        if (problem == null) {
            pass(name + " -> " + actual, seconds);
        } else {
            fail(name, seconds, problem + " answer=[" + actual + "]");
        }
    }

    /** A solution is valid when one substitution turns the cipher into dictionary words. */
    static String validate(String cipher, String answer) {
        if (answer == null) {
            return "no solution";
        }
        String cipherText = CryptogramSolver.Solver.normalize(cipher);
        String plain = CryptogramSolver.Solver.normalize(answer);
        if (cipherText.length() != plain.length()) {
            return "length changed";
        }
        int[] map = new int[26];
        Arrays.fill(map, -1);
        boolean[] used = new boolean[26];
        for (int i = 0; i < cipherText.length(); i++) {
            char c = cipherText.charAt(i);
            char p = plain.charAt(i);
            boolean cipherLetter = c >= 'A' && c <= 'Z';
            boolean plainLetter = p >= 'A' && p <= 'Z';
            if (cipherLetter != plainLetter) {
                return "punctuation or digit was encrypted at index " + i;
            }
            if (!cipherLetter) {
                if (c != p) {
                    return "changed a non-letter at index " + i;
                }
                continue;
            }
            int cipherIndex = c - 'A';
            int plainIndex = p - 'A';
            if (map[cipherIndex] < 0) {
                if (used[plainIndex]) {
                    return "two cipher letters map to " + p;
                }
                map[cipherIndex] = plainIndex;
                used[plainIndex] = true;
            } else if (map[cipherIndex] != plainIndex) {
                return "cipher letter " + c + " maps to more than one plaintext letter";
            }
        }
        Matcher matcher = WORD.matcher(plain);
        while (matcher.find()) {
            if (!CryptogramSolver.containsWord(matcher.group())) {
                return "not a dictionary word: " + matcher.group();
            }
        }
        return null;
    }

    private static String encrypt(String plain, int[] plainToCipher) {
        String text = CryptogramSolver.Solver.normalize(plain);
        StringBuilder builder = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= 'A' && c <= 'Z') {
                builder.append((char) ('A' + plainToCipher[c - 'A']));
            } else {
                builder.append(c);
            }
        }
        return builder.toString();
    }

    private static int[] randomKey(Random random) {
        List<Integer> letters = new ArrayList<Integer>();
        for (int i = 0; i < 26; i++) {
            letters.add(i);
        }
        Collections.shuffle(letters, random);
        int[] map = new int[26];
        for (int i = 0; i < 26; i++) {
            map[i] = letters.get(i);
        }
        return map;
    }

    private static void pass(String name, double seconds) {
        passed++;
        System.out.printf("PASS (%.3f s, %,d nodes) %s%n", seconds, CryptogramSolver.lastNodes, name);
    }

    private static void fail(String name, double seconds, String detail) {
        failed++;
        System.out.printf("FAIL (%.3f s) %s%n  %s%n", seconds, name, detail);
    }

    private static void check(String name, boolean condition, String detail) {
        if (condition) {
            pass(name, 0);
        } else {
            fail(name, 0, detail);
        }
    }
}
