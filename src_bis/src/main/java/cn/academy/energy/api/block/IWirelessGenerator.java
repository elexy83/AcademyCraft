package cn.academy.energy.api.block;

public interface IWirelessGenerator extends IWirelessUser {
    double getBandwidth();
    double pullEnergy(double amount);
}
