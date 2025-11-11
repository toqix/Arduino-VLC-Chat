import numpy as np
import matplotlib.pyplot as plt
from scipy import stats
import pandas as pd
import os

# --- Parameters of the experiment ---
PACKET_SIZES_BYTE = [1, 100, 200]
DISTANCES_CM = [2, 5, 10, 20, 30, 40]

# --- Statistics function (robust to empty data) ---
def mean_ci(data, confidence=0.98):
    """Return mean and half-width of 95% confidence interval."""
    n = len(data)
    if n == 0:
        # Return NaN (Not a Number) if no data
        return np.nan, np.nan
    
    mean = np.mean(data)
    
    if n == 1:
        # Cannot compute CI for a single point
        return mean, 0 
        
    sem = stats.sem(data)
    if sem == 0:
        # All values are the same, no variance
        return mean, 0

    h = sem * stats.t.ppf((1 + confidence) / 2., n - 1)
    return mean, h

# --- Data Processing Loop ---
all_results = []

print("Starting analysis... will skip any missing files.")

for size in PACKET_SIZES_BYTE:
    for dist in DISTANCES_CM:
        filename = f"experiment_data/network_stats_{size}byte_{dist}cm.csv"
        
        # Check if file exists before trying to load
        if not os.path.exists(filename):
            print(f"Warning: File not found, skipping: {filename}")
            continue

        # Load CSV data
        try:
            data = np.genfromtxt(
                filename,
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
            # Handle case of empty file (only header)
            if data.size == 0:
                print(f"Warning: File is empty, skipping: {filename}")
                continue
            
            # Ensure data is 1D array even if file has 1 row
            data = np.atleast_1d(data)

        except Exception as e:
            print(f"Error loading {filename}: {e}")
            continue

        # Convert 'corrupted' column to booleans
        corrupted_flags = np.array([s.strip().lower() == 'true' for s in data['corrupted']])

        # Separate successful and corrupted packets
        good_packets = data[~corrupted_flags]
        bad_packets = data[corrupted_flags]

        # --- Compute statistics for this run ---
        total_packets = len(data)
        successful_packets = len(good_packets)
        corrupted_rate = len(bad_packets) / total_packets * 100 if total_packets > 0 else 0

        # Compute delay (all packets)
        delay = data['delay']
        mean_delay, ci_delay = mean_ci(delay)

        # Compute throughput (only for successful packets)
        if successful_packets > 0:
            good_time_ms = good_packets['end'] - good_packets['start']
            # Calculate in bits per second ( * 1000 from ms)
            throughput_bps = (good_packets['size'] * 8 * 1000) / good_time_ms
            mean_throughput, ci_throughput = mean_ci(throughput_bps)
        else:
            mean_throughput, ci_throughput = 0, 0 # Or np.nan, np.nan

        # Store results
        all_results.append({
            'size': size,
            'distance': dist,
            'total_packets': total_packets,
            'successful_packets': successful_packets,
            'corrupted_rate': corrupted_rate,
            'mean_delay': mean_delay,
            'ci_delay': ci_delay,
            'mean_throughput': mean_throughput,
            'ci_throughput': ci_throughput
        })

print("...Analysis complete.")

# --- Create Pandas DataFrame from results ---
if not all_results:
    print("Error: No data was successfully loaded. Exiting.")
    exit()

df = pd.DataFrame(all_results)

# --- Print Summary Table ---
print("\n===== Experiment Summary Table =====")
# Format columns for better readability
pd.set_option('display.float_format', '{:,.2f}'.format)
print(df.to_string(index=False))
print("====================================\n")


# --- Plotting ---

print("Generating plots...")

# General plot style
plt.style.use('seaborn-v0_8-whitegrid')
plt.rcParams.update({
    'axes.titlesize': 16,
    'axes.labelsize': 13,
    'xtick.labelsize': 11,
    'ytick.labelsize': 11,
    'legend.fontsize': 11,
    'figure.figsize': (10, 6),
    'lines.linewidth': 2,
    'lines.markersize': 6
})

# Define consistent colors for packet sizes
colors = {
    1: '#1f77b4',   # Blue
    100: '#ff7f0e', # Orange
    200: '#2ca02c'  # Green
}

# === Plot 1 (Your Request): Throughput vs. Distance ===
plt.figure()
for size in PACKET_SIZES_BYTE:
    subset = df[df['size'] == size].sort_values('distance')
    if not subset.empty:
        plt.errorbar(
            subset['distance'], 
            subset['mean_throughput'], 
            yerr=subset['ci_throughput'],
            marker='o', 
            capsize=5, 
            label=f'{size} byte packets', 
            color=colors.get(size)
        )

plt.title('Average Throughput vs. Distance')
plt.xlabel('Distance (cm)')
plt.ylabel('Average Throughput (bits/s)')
plt.legend(loc='best')
plt.grid(True, which='both', linestyle='--')
plt.ylim(bottom=0) # Throughput cannot be negative
plt.tight_layout()


# === Plot 2: Average Delay vs. Distance ===
plt.figure()
for size in PACKET_SIZES_BYTE:
    subset = df[df['size'] == size].sort_values('distance')
    if not subset.empty:
        plt.errorbar(
            subset['distance'], 
            subset['mean_delay'], 
            yerr=subset['ci_delay'],
            marker='s', 
            capsize=5, 
            label=f'{size} byte packets', 
            color=colors.get(size)
        )

plt.title('Average Packet Delay vs. Distance')
plt.xlabel('Distance (cm)')
plt.ylabel('Average Delay (ms)')
plt.legend(loc='best')
plt.grid(True, which='both', linestyle='--')
plt.ylim(bottom=0) # Delay cannot be negative
plt.tight_layout()


# === Plot 3: Corruption Rate vs. Distance ===
plt.figure()
for size in PACKET_SIZES_BYTE:
    subset = df[df['size'] == size].sort_values('distance')
    if not subset.empty:
        plt.plot(
            subset['distance'], 
            subset['corrupted_rate'], 
            marker='x', 
            label=f'{size} byte packets', 
            color=colors.get(size)
        )

plt.title('Packet Corruption Rate vs. Distance')
plt.xlabel('Distance (cm)')
plt.ylabel('Corruption Rate (%)')
plt.legend(loc='best')
plt.grid(True, which='both', linestyle='--')
plt.ylim(0, 100) # Rate is a percentage
plt.tight_layout()


# === Plot 4, 5, 6: Heatmaps for Overview ===

# Helper function for heatmaps
def plot_heatmap(pivot_table, title, cbar_label, cmap='viridis'):
    if pivot_table.empty:
        print(f"Skipping heatmap '{title}' due to missing data.")
        return
    plt.figure(figsize=(10, 4))
    im = plt.imshow(pivot_table, aspect='auto', interpolation='nearest', cmap=cmap)
    
    plt.colorbar(im, label=cbar_label)
    plt.title(title)
    plt.xlabel('Distance (cm)')
    plt.ylabel('Packet Size (bytes)')
    plt.xticks(ticks=np.arange(len(pivot_table.columns)), labels=pivot_table.columns)
    plt.yticks(ticks=np.arange(len(pivot_table.index)), labels=pivot_table.index)
    plt.tight_layout()

# Pivot data for heatmaps
if not df.empty:
    try:
        throughput_pivot = df.pivot(index='size', columns='distance', values='mean_throughput')
        plot_heatmap(throughput_pivot, 'Heatmap: Average Throughput (bits/s)', 'Throughput (bits/s)', cmap='viridis')
    except Exception as e:
        print(f"Could not generate throughput heatmap: {e}")

    try:
        delay_pivot = df.pivot(index='size', columns='distance', values='mean_delay')
        plot_heatmap(delay_pivot, 'Heatmap: Average Delay (ms)', 'Delay (ms)', cmap='cividis')
    except Exception as e:
        print(f"Could not generate delay heatmap: {e}")

    try:
        corruption_pivot = df.pivot(index='size', columns='distance', values='corrupted_rate')
        plot_heatmap(corruption_pivot, 'Heatmap: Corruption Rate (%)', 'Corruption Rate (%)', cmap='Reds')
    except Exception as e:
        print(f"Could not generate corruption heatmap: {e}")


# --- Show all plots ---
print("Displaying plots...")
plt.show()
