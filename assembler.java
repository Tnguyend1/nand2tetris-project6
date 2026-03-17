import java.io.*;
import java.util.*;

public class Assembler {

    public static void main(String[] args) throws IOException {
        if (args.length != 1) {
            System.out.println("Usage: java Assembler file.asm");
            return;
        }
        String asmFile = args[0];
        String hackFile = asmFile.replace(".asm", ".hack");

        Assembler assembler = new Assembler();
        assembler.assemble(asmFile, hackFile);
        System.out.println("Assembly complete: " + hackFile);
    }

    private Map<String, Integer> symbolTable = new HashMap<>();
    private int nextVariableAddress = 16;

    public Assembler() {
        initSymbolTable();
    }

    private void initSymbolTable() {
        symbolTable.put("SP", 0);
        symbolTable.put("LCL", 1);
        symbolTable.put("ARG", 2);
        symbolTable.put("THIS", 3);
        symbolTable.put("THAT", 4);
        symbolTable.put("SCREEN", 16384);
        symbolTable.put("KBD", 24576);
        for (int i = 0; i <= 15; i++)
            symbolTable.put("R" + i, i);
    }

    public void assemble(String asmFile, String hackFile) throws IOException {
        List<String> lines = readLines(asmFile);

        // First pass: handle labels
        int romAddress = 0;
        for (String line : lines) {
            line = clean(line);
            if (line.isEmpty())
                continue;
            if (line.startsWith("(")) {
                String label = line.substring(1, line.length() - 1);
                symbolTable.put(label, romAddress);
            } else {
                romAddress++;
            }
        }

        // Second pass: generate hack
        BufferedWriter writer = new BufferedWriter(new FileWriter(hackFile));
        for (String line : lines) {
            line = clean(line);
            if (line.isEmpty() || line.startsWith("("))
                continue;

            if (line.startsWith("@")) {
                // A-instruction
                String symbol = line.substring(1);
                int address;
                if (symbol.matches("\\d+")) {
                    address = Integer.parseInt(symbol);
                } else {
                    if (!symbolTable.containsKey(symbol)) {
                        symbolTable.put(symbol, nextVariableAddress++);
                    }
                    address = symbolTable.get(symbol);
                }
                writer.write("0" + String.format("%15s", Integer.toBinaryString(address)).replace(' ', '0'));
            } else {
                // C-instruction
                String dest = null, comp = null, jump = null;

                String[] parts = line.split("=");
                if (parts.length == 2) {
                    dest = parts[0].trim();
                    line = parts[1].trim();
                } else {
                    line = parts[0].trim();
                }

                parts = line.split(";");
                if (parts.length == 2) {
                    comp = parts[0].trim();
                    jump = parts[1].trim();
                } else {
                    comp = parts[0].trim();
                }

                writer.write("111" + Code.comp(comp) + Code.dest(dest) + Code.jump(jump));
            }
            writer.newLine();
        }
        writer.close();
    }

    private List<String> readLines(String file) throws IOException {
        List<String> lines = new ArrayList<>();
        BufferedReader reader = new BufferedReader(new FileReader(file));
        String line;
        while ((line = reader.readLine()) != null)
            lines.add(line);
        reader.close();
        return lines;
    }

    private String clean(String line) {
        line = line.split("//")[0].trim();
        return line;
    }

    static class Code {
        private static final Map<String, String> destMap = new HashMap<>();
        private static final Map<String, String> jumpMap = new HashMap<>();
        private static final Map<String, String> compMap = new HashMap<>();

        static {
            // DEST table
            destMap.put(null, "000");
            destMap.put("M", "001");
            destMap.put("D", "010");
            destMap.put("MD", "011");
            destMap.put("A", "100");
            destMap.put("AM", "101");
            destMap.put("AD", "110");
            destMap.put("AMD", "111");

            // JUMP table
            jumpMap.put(null, "000");
            jumpMap.put("JGT", "001");
            jumpMap.put("JEQ", "010");
            jumpMap.put("JGE", "011");
            jumpMap.put("JLT", "100");
            jumpMap.put("JNE", "101");
            jumpMap.put("JLE", "110");
            jumpMap.put("JMP", "111");

            // COMP table
            compMap.put("0", "101010");
            compMap.put("1", "111111");
            compMap.put("-1", "111010");
            compMap.put("D", "001100");
            compMap.put("A", "110000");
            compMap.put("!D", "001101");
            compMap.put("!A", "110001");
            compMap.put("-D", "001111");
            compMap.put("-A", "110011");
            compMap.put("D+1", "011111");
            compMap.put("A+1", "110111");
            compMap.put("D-1", "001110");
            compMap.put("A-1", "110010");
            compMap.put("D+A", "000010");
            compMap.put("D-A", "010011");
            compMap.put("A-D", "000111");
            compMap.put("D&A", "000000");
            compMap.put("D|A", "010101");
            // M variants
            compMap.put("D+M", "000010");
            compMap.put("D-M", "010011");
            compMap.put("M-D", "000111");
            compMap.put("D&M", "000000");
            compMap.put("D|M", "010101");
            compMap.put("!M", "110001");
            compMap.put("-M", "110011");
            compMap.put("M+1", "110111");
            compMap.put("M-1", "110010");
        }

        static String dest(String mnemonic) {
            return destMap.getOrDefault(mnemonic, "000");
        }

        static String jump(String mnemonic) {
            return jumpMap.getOrDefault(mnemonic, "000");
        }

        static String comp(String mnemonic) {
            String a = "0";
            if (mnemonic.contains("M"))
                a = "1";
            String key = mnemonic.replace("M", "A");
            if (!compMap.containsKey(key))
                throw new RuntimeException("Invalid comp: " + mnemonic);
            return a + compMap.get(key);
        }
    }
}