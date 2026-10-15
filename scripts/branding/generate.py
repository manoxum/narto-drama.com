#!/usr/bin/env python3
"""Render the shared vector mark for web and Android from the same geometry."""
from pathlib import Path
root = Path(__file__).resolve().parents[2]
# A folded N ribbon with a small play cut-out; strong silhouette at favicon size.
path = 'M18 46V18h9l15 18V18h8v28h-9L26 28v18z'
cut = 'M30 27l8 5-8 5z'
svg = f'''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64" role="img" aria-label="Narto Studio">
<rect width="64" height="64" rx="16" fill="#101117"/>
<rect x=".5" y=".5" width="63" height="63" rx="15.5" fill="none" stroke="#33343F"/>
<path d="{path}" fill="#F24E63"/>
<path d="{cut}" fill="#101117"/>
</svg>\n'''
(root / 'assets/brand/narto-symbol.svg').write_text(svg)
(root / 'services/frontend/public/icon.svg').write_text(svg)
res = root / 'services/android/app/src/main/res'
(res / 'drawable').mkdir(exist_ok=True)
(res / 'drawable/narto_symbol.xml').write_text(f'''<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="64dp" android:height="64dp" android:viewportWidth="64" android:viewportHeight="64">
<path android:fillColor="#101117" android:pathData="M16,0h32Q64,0 64,16v32Q64,64 48,64H16Q0,64 0,48V16Q0,0 16,0z"/>
<path android:fillColor="#F24E63" android:pathData="{path}"/>
<path android:fillColor="#101117" android:pathData="{cut}"/>
</vector>\n''')
(res / 'drawable/narto_foreground.xml').write_text(f'''<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
<group android:translateX="22" android:translateY="22">
<path android:fillColor="#F24E63" android:pathData="{path}"/>
<path android:fillColor="#101117" android:pathData="{cut}"/>
</group>
</vector>\n''')
(res / 'drawable/narto_monochrome.xml').write_text(f'''<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
<group android:translateX="22" android:translateY="22"><path android:fillColor="#FFFFFF" android:pathData="{path}"/></group>
</vector>\n''')
for folder, monochrome in [('mipmap-anydpi-v26', ''), ('mipmap-anydpi-v33', '<monochrome android:drawable="@drawable/narto_monochrome"/>')]:
 (res / folder).mkdir(exist_ok=True)
 (res / folder / 'ic_launcher.xml').write_text(f'''<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
<background android:drawable="@color/icon_background"/>
<foreground android:drawable="@drawable/narto_foreground"/>{monochrome}
</adaptive-icon>\n''')
(res / 'values/colors.xml').write_text('<resources><color name="icon_background">#101117</color></resources>\n')
print('Shared SVG and Android adaptive icons generated.')
