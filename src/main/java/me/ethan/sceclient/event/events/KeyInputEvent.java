package me.ethan.sceclient.event.events;

import me.ethan.sceclient.event.*;

public class KeyInputEvent extends Event
{
    public final int keycode;
    
    public KeyInputEvent(final int keycode) {
        this.keycode = keycode;
    }
}
