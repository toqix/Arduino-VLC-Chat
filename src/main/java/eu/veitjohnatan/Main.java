package eu.veitjohnatan;


public class Main {
    public static void main(String[] args) throws Exception {
        System.out.println("Starting VLC connection...");
        VLCConnection connection = new VLCConnection(VLCConnectionConfiguration.defaultMacOS, System.out);
        connection.initialize();

        PerfomanceEvaluator perf = new PerfomanceEvaluator(connection);
        perf.run();

        //ConsoleChat chat = new ConsoleChat(connection);
        //chat.runChatApplication();


        connection.disconnect();
    }
}