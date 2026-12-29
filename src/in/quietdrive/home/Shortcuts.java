package in.quietdrive.home;

import java.util.Locale;

/** Only match short, unambiguous labels. A tie always opens the picker. */
final class Shortcuts {
    static int score(int shortcut,String label) {
        String name=label.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","");
        if(shortcut==Dashboard.BLUETOOTH){
            switch(name) {
                // Prefer the whole suite. A separate music player often lacks calls and pairing.
                case "bluetooth": case "bt":return 3;
                case "bluetoothmusic": case "btmusic": case "btaudio": case "bluetoothaudio":return 2;
                default:return 0;
            }
        }
        if(shortcut==Dashboard.EQUALIZER){
            switch(name) {
                case "eq": case "equalizer": case "equaliser":return 3;
                case "dsp": case "dspeq": case "soundsettings":return 1;
                default:return 0;
            }
        }
        return 0;
    }
}
