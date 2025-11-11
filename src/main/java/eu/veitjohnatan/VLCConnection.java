package eu.veitjohnatan;

import com.fazecast.jSerialComm.SerialPort;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

public class VLCConnection {
    private final VLCConnectionConfiguration configuration;
    private final PrintStream logger;

    private final SerialPort port;

    private PrintStream out;
    private BufferedReader in;

    private Thread readerThread;

    private final BlockingQueue<String> chatQueue = new LinkedBlockingQueue<>();
    private final BlockingQueue<String> deviceQueue = new LinkedBlockingQueue<>();

    public VLCConnection(VLCConnectionConfiguration configuration, PrintStream logger) {
        this.configuration = configuration;
        this.port = SerialPort.getCommPort(configuration.port);
        this.logger = logger;
    }

    public void initialize() throws Exception {
        // Set up the serial port
        log("[VLCConnection] Starting VLC connection...");

        port.setComPortParameters(115200, 8, SerialPort.ONE_STOP_BIT, SerialPort.NO_PARITY);
        port.setComPortTimeouts(SerialPort.TIMEOUT_READ_SEMI_BLOCKING, 0, 0); // 2s read timeout

        if (port.openPort()) {
            log("[VLCConnection] Port " + port.getSystemPortName() + " opened.");
        } else {
            throw new IOException("[VLCConnection] Failed to open port " + port.getSystemPortName());
        }

        // Output and input streams
        this.out = new PrintStream(port.getOutputStream(), true, StandardCharsets.UTF_8);
        this.in = new BufferedReader(
                new InputStreamReader(port.getInputStream(), StandardCharsets.UTF_8));

        log("[VLCConnection] Waiting for connection.");
        Thread.sleep(5000);

        startReceiverThread();
        Thread.sleep(100);

        log("[VLCConnection] Testing for VLC Device version.");
        // --- Send the command ---
        out.println("p");
        log("[VLCConnection] Sent command: p");

        String line = pollDevice(1000);
        if (line != null) {
            log("[VLCConnection] Received version: " + line);
        }else {
            throw new IOException("[VLCConnection] Failed to receive version");
        }

        log("[VLCConnection] Setting configuration");
        out.printf("a[%s]\n", configuration.address); // set the device address to AB
        Thread.sleep(100);
        out.println("c[1,0,5]"); // set number of retransmissions to 5
        Thread.sleep(100);
        out.printf("c[0,1,%d]\n", configuration.fecThreshold); // set FEC threshold to 30 (apply FEC to packets with payload >= 30)
        Thread.sleep(100);
        out.printf("c[0,2,%d]\n ", configuration.channelBusyThreshold);
        Thread.sleep(100);
        // Assume that everything worked and flush received device messages
        System.out.println(deviceQueue);
        flushDeviceQueue();
    }

    public boolean sendMessageWithSafeACK(String message) {
        log("[VLCConnection] Sending message: " + message);
        // Transmit message
        out.printf("m[%s\0,%s]\n", message, configuration.targetAddress);
        //Thread.sleep(10);

        // wait for the message to be transmitted
        long currentTime = System.currentTimeMillis();
        while(System.currentTimeMillis() - currentTime < 1000) {
           String line = pollDevice(200);
           if(line != null && line.equals("m[D]")) {
               line = pollDevice(200);
               if(line != null && line.equals("m[R,A]")) {
                   log("[VLCConnection] Message transmitted m[D] and ACK received.");
                   return true; // successfully transmitted can continue now
               }
           }
        }

        return false; // message could not be transmitted and maximum retransmit number has been reached
    }

    // Method to test network throughput, sends 'length' amount of raw bytes in a standard message m[..
    public boolean sendRawBytes(int length) {
        log("[VLCConnection] Sending " + length + " bytes.");

        // Prepare exactly `length` bytes
        byte[] bytes = new byte[length];
        // data bytes
        Arrays.fill(bytes, (byte) 187);

        // Send raw bytes over the OutputStream
        out.print("m[");  // message header
        out.writeBytes(bytes); // write raw bytes directly
        out.printf("\0,%s]\n", configuration.targetAddress);
        // stream is automatically flushed on \n character
        // Wait for message away signal
        long currentTime = System.currentTimeMillis();
        while (System.currentTimeMillis() - currentTime < 10000) { // High timeout as the m[D will always arrive after all retransmissions are done
            String line = pollDevice(200);
            if (line != null && line.equals("m[D]")) {
                line = pollDevice(200);

                if(line != null && line.equals("m[R,A]")) {
                    log("[VLCConnection] Message transmitted m[D] and ACK received.");
                    return true; // successfully transmitted can continue now
                }
                flushDeviceQueue(); // assume all other ack etc. are not of interest
                return false; // packet corrupted not received
            }
        }
        log("[VLCConnection] Sending " + length + " bytes timed out!");
        return false; // timeout
    }


    public void sendMessageUntilSuccess(String message) throws Exception {
        while(!this.sendMessageWithSafeACK(message)) {
        }
    }

    // Reads from the chat message queue, blocking for at most 'timeoutMs' ms and returning null if nothing is received after the timeout
    public String pollChat(long timeoutMs) {
        try {
            return chatQueue.poll(timeoutMs, TimeUnit.MILLISECONDS); // waits up to timeoutMs
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); // restore interrupted flag
            return null; // treat as no message
        }
    }

    // Reads from the device messages queue, blocking for at most 'timeoutMs' ms and returning null if nothing is received after the timeout
    private String pollDevice(long timeoutMs) {
        try {
            return deviceQueue.poll(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    private void flushDeviceQueue() {
        deviceQueue.clear();
    }

    public void startReceiverThread() {
        readerThread = new Thread(() -> {
            try {
                String line;
                while (!Thread.currentThread().isInterrupted()) {
                    if (in.ready()) { // only read if data available
                        line = in.readLine();
                        if (line == null) continue;

                        if (line.startsWith("m[R,D")) {
                            chatQueue.add(line.substring(6, line.length()-1));
                        } else if (line.startsWith("s")) {
                            /* skip */
                        } else {
                            deviceQueue.add(line);
                        }
                    }
                }
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }, "SerialReader");

        readerThread.start();
    }

    public void disconnect() throws Exception {
        log("[VLCConnection] Closing VLC Device connection.");

        // Kill reader thread
        readerThread.interrupt();

        // Close connection
        in.close();
        out.close();

        // Optional: keep the port open for reuse
        port.closePort();
        log("[VLCConnection] Port closed.");
    }

    public void listenMode() throws Exception{
        while(true) {
            Thread.sleep(100);
            String line = in.readLine();
            if (line != null) {
                log(line);
            }
        }
    }

    private void log(String msg) {
        if(logger != null) {
            logger.println(msg);
        }
    }
}
