package eu.veitjohnatan;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintStream;

public class PerfomanceEvaluator {

    VLCConnection connection;

    PrintStream consoleOut;
    BufferedReader consoleIn;

    // pre: Connection has been initialized
    public PerfomanceEvaluator(VLCConnection connection) {
        this.connection = connection;

        // for now use console for control
        consoleOut = System.out;
        consoleIn = new BufferedReader(new InputStreamReader(System.in));
    }

    public void run() throws Exception {
        consoleOut.println("[Performance Eval] Type t for transmit mode and r for receive mode ");
        boolean isTx;
        while (true) {
            String line = consoleIn.readLine(); // blocking read
            if (line.equalsIgnoreCase("t")) {
                isTx = true;
                break;
            } else if (line.equalsIgnoreCase("r")) {
                isTx = false;
                break;
            } else {
                consoleOut.println("[Performance Eval] Type r for transmit mode and t");
            }
        }

        if (isTx) {
            runTransmitter();
        } else {
            runReceiver();
        }
    }

    public void runTransmitter() throws Exception {
        // generate saturation traffic
        consoleOut.println("[Performance Eval] Running transmitter.");
        connection.sendMessageWithSafeACK("Starting transmitter");
        consoleOut.println("[Performance Eval] Specify payload size (bytes): ");
        int payloadSize;
        while (true) {
            try {
                payloadSize = Integer.parseInt(consoleIn.readLine()); // blocking read
                break;
            } catch (NumberFormatException x) {
                consoleOut.println("[Performance Eval] Invalid payload size " + x.getMessage());
            }
        }

        consoleOut.println("[Performance Eval] Starting repeated transmission, enter q to stop.");
        PerformanceStatistics stats = new PerformanceStatistics();
        stats.experimentStart = System.currentTimeMillis();
        while (true) {
            if (consoleIn.ready()) {
                if (consoleIn.readLine().equalsIgnoreCase("q")) {
                    break;
                }
            }
            long start = System.currentTimeMillis();
            boolean corrupted = !connection.sendRawBytes(payloadSize);
            long end = System.currentTimeMillis();

            stats.packets.add(new PerformanceStatistics.PacketStat(start, end, payloadSize, corrupted));
            Thread.sleep(10);
        }
        stats.experimentEnd = System.currentTimeMillis();

        consoleOut.println("[Performance Eval] Done transmitting.");
        consoleOut.println("[Performance Eval] provide a suffix for the generated csv file: ");
        String suffix = consoleIn.readLine();

        String projectRoot = System.getProperty("user.dir");
        String filePath = projectRoot + "/graphs/experiment_data/network_stats" + suffix + ".csv";
        consoleOut.println("[Performance Eval] Saving csv file to " + filePath);
        stats.writeToCSV(filePath);
    }

    public void runReceiver() throws Exception {
        consoleOut.println("[Performance Eval] Running receiver press q to exit.");
        consoleOut.println("[Performance Eval] Sending isalive message to fix weird problems.");
        connection.sendMessageWithSafeACK("Starting");
        while (true) {
            if (consoleIn.ready()) {
                if (consoleIn.readLine().equals("q")) {
                    break;
                }
            }
            String msg = connection.pollChat(1000);
            if (msg != null) {
                consoleOut.println("[Performance Eval] R: " + msg);
            }
        }
        consoleOut.println("[Performance Eval] Done running receiver.");
    }
}
