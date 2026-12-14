from pathlib import Path
d=Path('raw/smali/fr/neamar/kiss')
p=d/'MainActivity.smali'
s=p.read_text()
if 'Ldev/kisstab/Overview;' not in s:
 a='Landroid/view/MenuInflater;->inflate(ILandroid/view/Menu;)V'
 assert s.count(a)==2
 s=s.replace(a,a+'\n    invoke-static {p1}, Ldev/kisstab/Overview;->menu(Landroid/view/Menu;)V')
 a='.method public final onOptionsItemSelected(Landroid/view/MenuItem;)Z\n    .locals 4'
 assert a in s
 s=s.replace(a,a+'''
    invoke-static {p0, p1}, Ldev/kisstab/Overview;->select(Landroid/app/Activity;Landroid/view/MenuItem;)Z
    move-result v0
    if-eqz v0, :normal_kiss_menu
    return v0
    :normal_kiss_menu''')
 p.write_text(s)
p=d/'utils/LockAccessibilityService.smali'
s=p.read_text()
if 'Ldev/kisstab/Overview;' not in s:
 assert 'onServiceConnected()' not in s and 'onDestroy()' not in s
 p.write_text(s+'''
.method protected onServiceConnected()V
    .locals 0
    invoke-super {p0}, Landroid/accessibilityservice/AccessibilityService;->onServiceConnected()V
    sput-object p0, Ldev/kisstab/Overview;->service:Landroid/accessibilityservice/AccessibilityService;
    return-void
.end method

.method public onDestroy()V
    .locals 1
    const/4 v0, 0x0
    sput-object v0, Ldev/kisstab/Overview;->service:Landroid/accessibilityservice/AccessibilityService;
    invoke-super {p0}, Landroid/accessibilityservice/AccessibilityService;->onDestroy()V
    return-void
.end method
''')
