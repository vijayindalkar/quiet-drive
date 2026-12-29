package in.quietdrive.home;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;

/*
 * Component enumeration, IDs and explicit intents adapted from Tanmay Pandey's
 * Car Home 1.3.0 Apps.java, copyright 2026 Tanmay Pandey, MIT.
 * Full notice in assets/Car-Home-LICENSE.txt.
 */
final class Apps {
    static final class Item {
        final String id,label;
        final ResolveInfo info;
        Item(String id,String label,ResolveInfo info){this.id=id;this.label=label;this.info=info;}
    }

    static Intent intent(String id) {
        ComponentName c=ComponentName.unflattenFromString(id);
        if(c==null)throw new IllegalArgumentException("Invalid shortcut");
        return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(c).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
    }
    static List<Item> available(Context ctx) {
        PackageManager pm=ctx.getPackageManager();
        List<ResolveInfo> found=pm.queryIntentActivities(
            new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0);
        LinkedHashMap<String,Item> items=new LinkedHashMap<>();
        for(ResolveInfo r:found) {
            if(r.activityInfo==null || !r.activityInfo.exported || !r.activityInfo.enabled)continue;
            String pkg=r.activityInfo.packageName;
            if(pkg.equals(ctx.getPackageName()))continue;
            String id=new ComponentName(pkg,r.activityInfo.name).flattenToString();
            String label=pkg;
            try {
                CharSequence name=r.loadLabel(pm);
                if(name!=null)label=name.toString().trim();
            } catch(RuntimeException ignored) { /* A package can disappear during a query. */ }
            items.put(id,new Item(id,label,r));
        }
        List<Item> all=new ArrayList<>(items.values());
        Collections.sort(all,(a,b)->a.label.compareToIgnoreCase(b.label));
        return all;
    }

    static Item likely(List<Item> apps,int slot) {
        int best=0;
        Item chosen=null;
        for(Item item:apps) {
            int score=Shortcuts.score(slot,item.label);
            if(score>best){chosen=item;best=score;}
            else if(score==best)chosen=null;
        }
        return chosen;
    }
}
