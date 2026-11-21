package cn.lambdalib2.auxgui;

import cn.lambdalib2.event.Event;

public class OpenAuxGuiEvent extends Event {
    public final AuxGui gui;

    public OpenAuxGuiEvent(AuxGui _gui) {
        gui = _gui;
    }
}
