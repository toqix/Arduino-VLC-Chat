package eu.veitjohnatan;

public class VLCConnectionConfiguration {
   public String port;
   public String address;
   public String targetAddress;
   public long transmitTimeout = 4000;
   public int fecThreshold = 30;
   public int channelBusyThreshold = 3;

   public VLCConnectionConfiguration(String port, String address, String targetAddress) {
       this.port = port;
       this.address = address;
       this.targetAddress = targetAddress;
   }

   public static VLCConnectionConfiguration defaultMacOS = new VLCConnectionConfiguration("/dev/cu.usbmodem1101", "AB", "BC");
   public static VLCConnectionConfiguration defaultWindows11 = new VLCConnectionConfiguration("/dev/cu.usbmodem2101", "BC", "AB");
}
