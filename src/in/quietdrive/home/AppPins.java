package in.quietdrive.home;

import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;

/** Per-user drawer order. Store only launcher component IDs that the user pins.
 * Resolve against the current launchable list, never launch an ID from preferences. */
final class AppPins {
    static final int LIMIT=3;
    private static final String KEY="drawerPin";
    private final SharedPreferences prefs;
    private final List<Apps.Item> pins=new ArrayList<>(LIMIT);

    AppPins(SharedPreferences prefs,List<Apps.Item> available){
        this.prefs=prefs;
        for(int i=0;i<LIMIT;i++){
            String id=prefs.getString(KEY+i,null);
            if(id==null)continue;
            for(Apps.Item app:available)if(id.equals(app.id)){
                if(!pins.contains(app))pins.add(app);
                break;
            }
        }
    }
    int size(){return pins.size();}
    boolean contains(Apps.Item item){return pins.contains(item);}
    boolean toggle(Apps.Item item){
        if(!pins.remove(item)){
            if(pins.size()>=LIMIT)return false;
            pins.add(item);
        }
        SharedPreferences.Editor edit=prefs.edit();
        for(int i=0;i<LIMIT;i++){
            if(i<pins.size())edit.putString(KEY+i,pins.get(i).id);
            else edit.remove(KEY+i);
        }
        edit.apply();
        return true;
    }
    List<Apps.Item> order(List<Apps.Item> available,boolean only){
        List<Apps.Item> result=new ArrayList<>(pins);
        if(!only)for(Apps.Item app:available)if(!pins.contains(app))result.add(app);
        return result;
    }
}
