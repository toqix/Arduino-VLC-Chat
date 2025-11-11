# This script was generated with GPT-5
import numpy as np
import matplotlib.pyplot as plt
from scipy import stats

# --- Load CSV (read 'corrupted' as string) ---
data = np.genfromtxt(
    'experiment_data/network_stats_1byte_20cm.csv',
    delimiter=',',
    skip_header=1,
    comments='#',
    dtype=[('id', 'i4'),
           ('start', 'f8'),
           ('end', 'f8'),
           ('delay', 'f8'),
           ('size', 'i4'),
           ('corrupted', 'U10')]
)

# Convert 'corrupted' column to booleans
corrupted_flags = np.array([s.strip().lower() == 'true' for s in data['corrupted']])

# Separate successful and corrupted packets
good_packets = data[~corrupted_flags]
bad_packets = data[corrupted_flags]

# --- Compute throughput (only for successful packets) ---
good_time = good_packets['end'] - good_packets['start']
# CHANGED: Multiplied by 1000 to convert from bits/ms to bits/s
throughput = (good_packets['size'] * 8 * 1000) / good_time  # bits per s
delay = data['delay']

# --- Compute statistics ---
def mean_ci(data, confidence=0.95):
    """Return mean and half-width of 95% confidence interval."""
    n = len(data)
    if n <= 1:
        return np.mean(data), 0
    mean = np.mean(data)
    sem = stats.sem(data)
    h = sem * stats.t.ppf((1 + confidence) / 2., n - 1)
    return mean, h

mean_delay, ci_delay = mean_ci(delay)
mean_throughput, ci_throughput = mean_ci(throughput)
corrupted_rate = len(bad_packets) / len(data) * 100

# --- Style configuration ---
plt.style.use('seaborn-v0_8-whitegrid')
plt.rcParams.update({
    'axes.titlesize': 16,
    'axes.labelsize': 13,
    'xtick.labelsize': 11,
    'ytick.labelsize': 11,
    'legend.fontsize': 11,
    'figure.figsize': (10, 5),
    'lines.linewidth': 2,
})

# --- Plot 1: Packet Delay ---
plt.figure()
plt.plot(data['id'], delay, color='#1E88E5', marker='o', markersize=4, label='Packet Delay')
plt.axhline(mean_delay, color='gray', linestyle='--', label=f'Average Delay = {mean_delay:.2f} ± {ci_delay:.2f} ms (95% CI)')
plt.fill_between(data['id'], mean_delay - ci_delay, mean_delay + ci_delay, color='gray', alpha=0.15)
plt.title("Network Packet Delay per Transmission")
plt.xlabel("Packet Sequence Number")
plt.ylabel("Delay (milliseconds)")
plt.legend(loc='upper right')
plt.tight_layout()
plt.show()

# --- Plot 2: Throughput per Successful Packet ---
plt.figure()
plt.plot(good_packets['id'], throughput, color='#43A047', marker='s', markersize=4, label='Packet Throughput')
# CHANGED: Updated label from bits/ms to bits/s
plt.axhline(mean_throughput, color='gray', linestyle='--', label=f'Average Throughput = {mean_throughput:.2f} ± {ci_throughput:.2f} bits/s (95% CI)')
plt.fill_between(good_packets['id'], mean_throughput - ci_throughput, mean_throughput + ci_throughput, color='gray', alpha=0.15)
plt.title("Effective Throughput per Successfully Transmitted Packet")
plt.xlabel("Packet Sequence Number")
# CHANGED: Updated y-axis label from bits/ms to bits/s
plt.ylabel("Throughput (bits per second)")
plt.legend(loc='upper right')
plt.tight_layout()
plt.show()

# --- Plot 3: Packet Integrity Summary ---
plt.figure(figsize=(6, 6))
plt.pie(
    [100 - corrupted_rate, corrupted_rate],
    labels=['Successful Packets', 'Corrupted Packets'],
    autopct='%1.1f%%',
    colors=['#66BB6A', '#EF5350'],
    startangle=90,
    wedgeprops={'edgecolor': 'white', 'linewidth': 1.2}
)
plt.title("Packet Transmission Integrity Distribution")
plt.tight_layout()
plt.show()

# --- Summary Statistics Output ---
print("===== Network Performance Summary =====")
print(f"Total Packets: {len(data)}")
print(f"Successful Packets: {len(good_packets)}")
print(f"Corrupted Packets: {len(bad_packets)} ({corrupted_rate:.2f}%)")
print(f"Average Delay: {mean_delay:.3f} ± {ci_delay:.3f} ms (95% CI)")
# CHANGED: Updated print output from bits/ms to bits/s
print(f"Average Throughput: {mean_throughput:.3f} ± {ci_throughput:.3f} bits/s (95% CI)")
print("=======================================")