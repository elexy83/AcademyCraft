package cn.academy.energy.api.block;

public interface IWirelessReceiver extends IWirelessUser {
    double getMaxReceive();
    double getCurrentEnergy();
    void   receiveEnergy(double amount);
}
