package dev.local.aaswitch;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Map;
import java.util.TreeMap;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** Static policy checks on the source manifest and accessibility/widget configs. */
public class ManifestPolicyTest {
    private static final String NS = "http://schemas.android.com/apk/res/android";

    private static Document parse(String path) throws Exception {
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
        f.setNamespaceAware(true);
        f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        return f.newDocumentBuilder().parse(new File(path));
    }

    private static String a(Element e, String name) { return e.getAttributeNS(NS, name); }

    @Test public void requestsNoPermissions() throws Exception {
        Document d = parse("src/main/AndroidManifest.xml");
        assertEquals(0, d.getElementsByTagName("uses-permission").getLength());
        assertEquals(0, d.getElementsByTagName("uses-permission-sdk-23").getLength());
        assertEquals(0, d.getElementsByTagName("permission").getLength());
    }

    @Test public void exportedComponentPolicy() throws Exception {
        Document d = parse("src/main/AndroidManifest.xml");
        Map<String, String> exported = new TreeMap<>();
        for (String tag : new String[] {"activity", "activity-alias", "service", "receiver", "provider"}) {
            NodeList list = d.getElementsByTagName(tag);
            for (int i = 0; i < list.getLength(); i++) {
                Element e = (Element) list.item(i);
                String value = a(e, "exported");
                assertFalse(tag + " " + a(e, "name") + " must declare android:exported explicitly", value.isEmpty());
                if ("true".equals(value)) exported.put(a(e, "name"), a(e, "permission"));
            }
        }
        Map<String, String> expected = new TreeMap<>();
        expected.put(".MainActivity", "");
        expected.put(".RoutineActivity", "");
        expected.put(".ServerAccessibility", "android.permission.BIND_ACCESSIBILITY_SERVICE");
        expected.put(".RestartTile", "android.permission.BIND_QUICK_SETTINGS_TILE");
        assertEquals(expected, exported);
    }

    @Test public void routineLauncherDisabledByDefault() throws Exception {
        NodeList list = parse("src/main/AndroidManifest.xml").getElementsByTagName("activity");
        boolean found = false;
        for (int i = 0; i < list.getLength(); i++) {
            Element e = (Element) list.item(i);
            if (".RoutineActivity".equals(a(e, "name"))) {
                assertEquals("false", a(e, "enabled"));
                found = true;
            }
        }
        assertTrue(found);
    }

    @Test public void backupDisabled() throws Exception {
        Element app = (Element) parse("src/main/AndroidManifest.xml").getElementsByTagName("application").item(0);
        assertEquals("false", a(app, "allowBackup"));
    }

    @Test public void accessibilityConfigIsNarrow() throws Exception {
        Element s = parse("src/main/res/xml/accessibility_config.xml").getDocumentElement();
        assertEquals(MenuReader.TARGET_PACKAGE, a(s, "packageNames"));
        assertEquals("false", a(s, "canPerformGestures"));
        assertEquals("false", a(s, "isAccessibilityTool"));
        assertFalse(a(s, "accessibilityFlags").contains("flagRetrieveInteractiveWindows"));
        assertFalse(a(s, "accessibilityFlags").contains("flagRequestFilterKeyEvents"));
        assertFalse(a(s, "accessibilityFlags").contains("flagRequestTouchExplorationMode"));
    }

    @Test public void widgetsNeverPoll() throws Exception {
        for (String f : new String[] {"src/main/res/xml/widget_info.xml", "src/main/res/xml/restart_widget_info.xml"}) {
            assertEquals(f, "0", a(parse(f).getDocumentElement(), "updatePeriodMillis"));
        }
    }
}
