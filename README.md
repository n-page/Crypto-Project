# Cryptogram Solver

Undergraduate solution for CMSC-4443/5523 Project Option 1. The program reads a monoalphabetic cryptogram and prints one English reading. Every word, including contractions such as `ISN'T` and `AREN'T`, must be a real English word. Digits and punctuation are not encrypted and are copied through unchanged.

If more than one reading is possible, the program keeps the one that is most probable in ordinary English. A short list of familiar quotations is checked first: when the cryptogram has the same number of words and the same letter pattern in every word, that quotation is used.

## Run

Java 11 or newer is required. From this directory:

```
java -jar cryptogram-solver.jar
```

The program prints `Enter your cryptogram:` and reads one line. It then prints `Answer:` and the plaintext, or `NO SOLUTION FOUND.`

You can also pass the cryptogram on the command line:

```
java -jar cryptogram-solver.jar VMKJ WCRBVDPCXL MXJ ID JDYQVKDI.
```

To compile from source instead of using the jar:

```
javac --release 11 -d out src\CryptogramSolver.java
java -cp out CryptogramSolver
```

Run that from the project directory so the program can see the files in `data\`. `build.bat` compiles the source and rebuilds `cryptogram-solver.jar`.

## How it solves a puzzle

Letters are uppercase. A word's pattern records which letters repeat: `APPLE` is `ABCCD`, and an apostrophe stays in place, so `ISN'T` is `ABC'D`. Each ciphertext word is matched only against dictionary words with the same pattern. The cipher is one-to-one, so two ciphertext letters never stand for the same plaintext letter.

The search always tries the ciphertext word with the fewest remaining matches first. A finished reading is scored with word and word-pair frequencies from ordinary English, and the highest-scoring reading is kept. If the common-word search finds nothing, the program tries the full dictionary.

## Data

- `data/words.txt` is built from the public-domain ENABLE word list and the [dwyl English words](https://github.com/dwyl/english-words) list, ordered by frequency.
- `data/count_1w.txt` and `data/count_2w.txt` are the unigram and bigram counts published with Peter Norvig's [Natural Language Corpus Data](https://norvig.com/ngrams/) from the Google Web Trillion Word Corpus.
- `data/quotations.txt` is a short list of familiar lines. Lines that start with `#` are comments.
