package eu.veitjohnatan;

import java.util.LinkedList;
import java.util.List;
import java.io.FileWriter;
import java.io.IOException;

public class PerformanceStatistics {
    public long experimentStart = 0;
    public long experimentEnd = 0;

    public List<PacketStat> packets = new LinkedList<>();

    public static class PacketStat {
        long startTime;
        long endTime;
        int size;
        boolean corrupted;

        public PacketStat(long startTime, long endTime, int size, boolean corrupted) {
            this.startTime = startTime;
            this.endTime = endTime;
            this.size = size;
            this.corrupted = corrupted;
        }
    }

    public void writeToCSV(String filePath) {
        try (FileWriter writer = new FileWriter(filePath)) {
            writer.write("packet_id,start_time,end_time,delay_ms,size_bytes,corrupted\n");
            int id = 1;
            for (PacketStat p : packets) {
                long delay = p.endTime - p.startTime;
                writer.write(String.format("%d,%d,%d,%d,%d,%b\n",
                        id++, p.startTime, p.endTime, delay, p.size, p.corrupted));
            }

            // Optionally write summary statistics
            long duration = experimentEnd - experimentStart;
            long totalBytes = packets.stream().mapToLong(p -> p.size).sum();
            double throughputKbps = (totalBytes * 8.0 / duration); // bits/ms = Kbps if ms used

            writer.write(String.format("\n# Experiment Duration (ms):,%d\n", duration));
            writer.write(String.format("# Total Packets:,%d\n", packets.size()));
            writer.write(String.format("# Total Data (bytes):,%d\n", totalBytes));
            writer.write(String.format("# Average Throughput (Kbps):,%.3f\n", throughputKbps));

            System.out.println("CSV file written to " + filePath);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
