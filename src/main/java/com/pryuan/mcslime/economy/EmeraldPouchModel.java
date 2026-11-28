package com.pryuan.mcslime.economy;

/**
 * Pure domain model for the player's virtual Emerald Coin Pouch,
 * supporting lossless 1:1 deposit/withdrawal of vanilla Minecraft Emeralds
 * and spending for Refinery crafts & ranch upgrades.
 */
public class EmeraldPouchModel {
    private long balance;

    public EmeraldPouchModel() {
        this(0L);
    }

    public EmeraldPouchModel(long initialBalance) {
        this.balance = Math.max(0L, initialBalance);
    }

    public long getBalance() {
        return balance;
    }

    public void setBalance(long balance) {
        this.balance = Math.max(0L, balance);
    }

    public void deposit(long amount) {
        if (amount <= 0) return;
        this.balance = Math.min(Long.MAX_VALUE - 1024L, this.balance + amount);
    }

    public boolean canAfford(long cost) {
        return cost >= 0 && this.balance >= cost;
    }

    public boolean spend(long cost) {
        if (cost < 0 || this.balance < cost) {
            return false;
        }
        this.balance -= cost;
        return true;
    }

    /**
     * Withdraws up to {@code requested} emeralds as physical vanilla Emeralds.
     *
     * @return the actual number withdrawn (0..requested).
     */
    public int withdraw(int requested) {
        if (requested <= 0 || this.balance <= 0) return 0;
        int actual = (int) Math.min(requested, this.balance);
        this.balance -= actual;
        return actual;
    }
}
