export type PingListener = () => void;

/**
 * Content-free realtime "new_op" wake-up broadcaster (I-15, §6.3).
 *
 * Emits ONLY a signal that new ciphertext is available for a vault—never note
 * content, titles, counts, or device names.
 */
export class RealtimeNotifier {
  private readonly listeners = new Map<string, Set<PingListener>>();

  public subscribe(vaultId: string, listener: PingListener): () => void {
    let set = this.listeners.get(vaultId);
    if (!set) {
      set = new Set();
      this.listeners.set(vaultId, set);
    }
    set.add(listener);
    return () => {
      set.delete(listener);
      if (set.size === 0) {
        this.listeners.delete(vaultId);
      }
    };
  }

  public notifyNewOp(vaultId: string): void {
    const set = this.listeners.get(vaultId);
    if (!set) return;
    for (const listener of set) {
      listener();
    }
  }
}
