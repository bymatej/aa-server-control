package dev.local.aaswitch;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.pm.ActivityInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import java.util.Map;
import java.util.TreeMap;

import org.junit.Test;
import org.junit.runner.RunWith;

/** Checks the installed (merged) manifest, not just the source file. */
@RunWith(AndroidJUnit4.class)
public class ManifestRuntimeTest {
    @SuppressWarnings("deprecation")
    private PackageInfo info() throws Exception {
        int flags = PackageManager.GET_PERMISSIONS | PackageManager.GET_ACTIVITIES | PackageManager.GET_SERVICES
                | PackageManager.GET_RECEIVERS | PackageManager.GET_PROVIDERS | PackageManager.MATCH_DISABLED_COMPONENTS;
        return Device.context().getPackageManager().getPackageInfo(Device.context().getPackageName(), flags);
    }

    @Test public void installedAppRequestsNoPermissions() throws Exception {
        String[] requested = info().requestedPermissions;
        assertTrue("unexpected permissions: " + (requested == null ? "" : String.join(",", requested)),
                requested == null || requested.length == 0);
    }

    @Test public void exportedComponentsMatchPolicy() throws Exception {
        PackageInfo p = info();
        Map<String, String> exported = new TreeMap<>();
        for (ActivityInfo a : p.activities) if (a.exported) exported.put(a.name, String.valueOf(a.permission));
        for (ServiceInfo s : p.services) if (s.exported) exported.put(s.name, String.valueOf(s.permission));
        if (p.receivers != null) for (ActivityInfo r : p.receivers) if (r.exported) exported.put(r.name, String.valueOf(r.permission));
        assertTrue(p.providers == null || p.providers.length == 0);

        Map<String, String> expected = new TreeMap<>();
        expected.put(MainActivity.class.getName(), "null");
        expected.put(RoutineActivity.class.getName(), "null");
        expected.put(ServerAccessibility.class.getName(), "android.permission.BIND_ACCESSIBILITY_SERVICE");
        expected.put(RestartTile.class.getName(), "android.permission.BIND_QUICK_SETTINGS_TILE");
        assertEquals(expected, exported);
    }

    @Test public void routineActivityDisabledInManifest() throws Exception {
        for (ActivityInfo a : info().activities) {
            if (a.name.equals(RoutineActivity.class.getName())) assertFalse(a.enabled);
        }
    }
}
