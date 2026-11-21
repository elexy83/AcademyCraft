package cn.academy.terminal.app;

import cn.academy.client.auxgui.FreqTransmitterUI;
import cn.academy.terminal.App;
import cn.academy.terminal.AppEnvironment;
import cn.academy.client.auxgui.TerminalUI;
import cn.academy.terminal.RegApp;
import cn.lambdalib2.util.Side;

/**
 * @author WeAthFolD
 */
public class AppFreqTransmitter extends App {
    
    @RegApp
    public static AppFreqTransmitter instance = new AppFreqTransmitter();

    private AppFreqTransmitter() {
        super("freq_transmitter");
    }

    @Override
        public AppEnvironment createEnvironment() {
        return new AppEnvironment() {
            @Override
                        public void onStart() {
                TerminalUI.passOn(new FreqTransmitterUI());
            }
        };
    }

}