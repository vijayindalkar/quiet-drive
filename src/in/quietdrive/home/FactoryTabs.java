package in.quietdrive.home;

import android.content.Intent;

/** Optional factory navigation for a deliberate tap. A null result asks the
 * caller to use its ordinary Bluetooth shortcut, without vendor extras. */
final class FactoryTabs {
    // View IDs from the two T3 p1 builds reviewed by FactoryMusic. Other
    // versions can use different IDs, even under the same app version label.
    static final int PHONEBOOK=0x7f08001b;
    static final int PAIRING=0x7f08001d;
    static final int SETTINGS=0x7f08001e;

    private FactoryTabs(){}

    static Intent intent(BluetoothLink link,int tab){
        if(link==null||(tab!=PHONEBOOK&&tab!=PAIRING&&tab!=SETTINGS))return null;
        // Reuse the live link's current-package check, without a second APK
        // scan. Only take its explicit component. A music request would also
        // select the audio source on resume.
        Intent verified=link.musicIntent();
        if(verified==null||verified.getComponent()==null)return null;
        return new Intent().setComponent(verified.getComponent())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("mUI",tab);
    }
}
