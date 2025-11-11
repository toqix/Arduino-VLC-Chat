package eu.veitjohnatan;

import java.io.BufferedReader;
import java.io.InputStreamReader;

public class ConsoleChat {
   VLCConnection connection;

   //pre: connection is initialized
   public ConsoleChat(VLCConnection connection) {
       this.connection = connection;
   }

   public void runChatApplication() throws Exception {
       System.out.println("Chat Application Ready:");
       BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
       String input;
       while (true) {
           if(in.ready()) {
               input = in.readLine();
               if (input.equals("exit")) {
                   break;
               }
               connection.sendMessageUntilSuccess(input);
               System.out.println("S: " + input);

           }else {
               String msg = connection.pollChat(200);
               if(msg != null) {
                   System.out.println("R: " + msg);
               }
           }
           Thread.sleep(50);
       }
   }


}
