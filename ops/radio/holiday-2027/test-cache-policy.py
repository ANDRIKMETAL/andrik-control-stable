import runpy,subprocess
from pathlib import Path
from tempfile import TemporaryDirectory
s=runpy.run_path('apply-holiday-cache-policy.py',init_globals={'OLD_OVERLAY':'// v2','OVERLAY':'// v3'})
src="""// v2
let touches=0;
function preparedClipTickerStaleR1434(readyPath,item){touches++;return true;}
function refreshOnePreparedClipTickerR1457(){touches++;}
function validCache(sourcePath,readyPath,item){return preparedClipValidR742(sourcePath,readyPath,item) && !preparedClipTickerStaleR1434(readyPath,item);}
function preparedClipValidR742(sourcePath,readyPath,item){return readyPath==='valid';}
function follower(isFrame,chunk,r1085){if(isFrame&&Buffer.isBuffer(chunk))holidayOverlayR2027.apply(chunk,r1085);const dupOk=r1085.originalVideoWrite(r1085.lastFrame);}
const preparedClipPendingR742=0;
const status={clipPreparationR1469:{pending:preparedClipPendingR742,}};
const assert=require('node:assert/strict');
assert.equal(preparedClipTickerStaleR1434('valid',{}),false);
refreshOnePreparedClipTickerR1457();
assert.equal(touches,0);
assert.equal(validCache('source','valid',{}),true);
assert.equal(validCache('source','missing',{}),false);
assert.equal(status.clipPreparationR1469.tickerAutoReencode,false);
console.log('PASS: cosmetic ticker work never starts; valid cache reused; missing or invalid cache still rejected.');
"""
result=s['validate'](src)
assert b'preparedClipValidR742(sourcePath,readyPath,item) && !preparedClipTickerStaleR1434(readyPath,item)' in result
assert result.count(b'CLIP_TICKER_AUTO_REENCODE_R2027')==4
with TemporaryDirectory() as d:
 p=Path(d)/'policy.cjs';p.write_bytes(result)
 subprocess.run(['node',str(p)],check=True)
