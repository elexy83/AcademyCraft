package cn.academy.energy.api.block;

/**
 * Interface for the Energy Matrix tile entity.
 */
public interface IWirelessMatrix extends IWirelessUser {
    String getSsid();
    double getBandwidth();
    int    getCapacity();
    double getRange();
}
