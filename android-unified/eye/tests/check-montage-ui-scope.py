"""Static prerequisite checks: does NOT replace Android layout or playback QA."""
from pathlib import Path

repo = Path(__file__).resolve().parents[2]
eye = repo / 'eye'
code = eye / 'code'
source = (code / 'MontageProject.java').read_text(encoding='utf-8')
home = (code / 'Home.java').read_text(encoding='utf-8')

assert 'private static final int CAP=MontagePolicy.MAX_CLIPS' in source or 'CAP=12' in source or 'CAP=TimelinePolicy.MAX_CLIPS' in source
assert 'mediaPanel,edit,audioPanel,titlesPanel,exportPanel' in source
assert 'dashboardPage.addView(montage.dock()' in home
assert 'open&&!dashboardIme?View.VISIBLE:View.GONE' in home
for component in ('Header','TimelinePanel','MediaPanel','ClipPanel','AudioPanel','TitlesPanel','ExportPanel'):
    assert (code / f'Montage{component}.java').is_file(), component
assert 'FastTrim.inspect(' in source and 'checkedFast.equals(fastRequest())' in source
print("MONTAGE UI WIRING PASS (static; not an Android UI test)")
