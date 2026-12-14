import re,pathlib
p=pathlib.Path('tab/AndroidManifest.xml').read_text()
p=p.replace('package="fr.neamar.kiss"', 'package="fr.neamar.kiss.tab"').replace('fr.neamar.kiss.DYNAMIC','fr.neamar.kiss.tab.DYNAMIC').replace('android:authorities="fr.neamar.kiss.', 'android:authorities="fr.neamar.kiss.tab.').replace('@string/app_name','KISS Tab')
p=p.replace('<application ', '<uses-permission android:name="android.permission.PACKAGE_USAGE_STATS"/>\n    <application ',1)
p=p.replace('</application>', '''<activity android:name="dev.kisstab.Overview" android:label="KISS Tab Recents" android:theme="@android:style/Theme.Material.NoActionBar" android:resizeableActivity="true" android:exported="true" android:launchMode="singleTop" android:taskAffinity="fr.neamar.kiss.tab.overview" android:excludeFromRecents="true">
<intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter>
</activity></application>''')
p=p.replace('android:name="fr.neamar.kiss.utils.LockAccessibilityService"','android:label="KISS Tab lock and Recents" android:name="fr.neamar.kiss.utils.LockAccessibilityService"')
p=re.sub(r'@(?!android:)', '@*fr.neamar.kiss:',p)
pathlib.Path('AndroidManifest.xml').write_text(p)
