import { createRequire } from 'node:module';
import { fileURLToPath } from 'node:url';
const root = fileURLToPath(new URL('../../', import.meta.url));
process.chdir(root);
const require = createRequire(new URL('../../services/frontend/package.json', import.meta.url));
const { chromium } = require('@playwright/test');
import { readFileSync, chmodSync } from 'node:fs';
import { spawn, spawnSync } from 'node:child_process';
const browser = await chromium.launch({channel:'chromium'});
const context = await browser.newContext({baseURL:'https://narto.local.com'});
let device;
try {
 const response=await context.request.put('/api/progress/episode%3Ao-marido-rejeitado-e-o-rei-oculto%3A1',{data:{position:58,duration:100,completed:false,observed_at:new Date(Date.now()-120000).toISOString()}});
 if(!response.ok()) throw new Error('Test profile initialization failed');
 const page=await context.newPage();await page.goto('/');
 await page.getByRole('button',{name:'Emparelhar Android'}).click();
 await page.getByRole('button',{name:'Gerar QR de emparelhamento'}).click();
 const qr=page.getByRole('img',{name:'QR para emparelhar o Android'});
 await qr.waitFor();await qr.screenshot({path:'.runtime/live-pairing-qr.png'});chmodSync('.runtime/live-pairing-qr.png',0o600);
 spawnSync('adb',['shell','run-as','studio.narto.android','mkdir','-p','files'],{stdio:'ignore'});
 const copied=spawnSync('adb',['shell','run-as','studio.narto.android','tee','files/pairing-test-qr.png'],{input:readFileSync('.runtime/live-pairing-qr.png'),stdio:['pipe','ignore','pipe']});
 if(copied.status!==0) throw new Error('Cannot install private test QR');
 const test=spawn('adb',['shell','am','instrument','-w','-e','live_sync','1','-e','class','studio.narto.android.pairing.LiveSyncTest','studio.narto.android.test/androidx.test.runner.AndroidJUnitRunner']);
 setTimeout(()=>spawnSync('adb',['shell','am','start','-n','studio.narto.android/.MainActivity'],{stdio:'ignore'}),2000);
 let output='';test.stdout.on('data',chunk=>{output+=chunk});test.stderr.on('data',()=>{});
 const completed=new Promise(resolve=>test.on('close',code=>resolve(code)));
 const deadline=Date.now()+45000;
 while(Date.now()<deadline){
  const items=await (await context.request.get('/api/pairing/devices')).json();
  device=items.find(v=>!v.approved_at);
  if(device){await page.getByRole('button',{name:`Confirmar código ${device.code}`}).click();break}
  await new Promise(resolve=>setTimeout(resolve,500));
 }
 if(!device){test.kill();throw new Error('Android did not claim the test QR: '+output.slice(-2000))}
 const exit=await Promise.race([completed,new Promise(resolve=>setTimeout(()=>resolve(-1),45000).unref())]);
 if(exit!==0||!output.includes('OK (1 test)')){test.kill();throw new Error('Native QR/sync failed: '+output.slice(-2000))}
 const entries=await(await context.request.get('/api/library')).json();
 if(!entries.some(v=>v.series.slug==='rejeitando-as-cinco-destinadas'&&v.position===37))throw new Error('Web did not receive Android history');
 console.log('Actual HTTPS QR decoded on Android, web approval, bidirectional history exchange and idempotent retry passed');
} finally {
 if(device)await context.request.delete('/api/pairing/'+encodeURIComponent(device.sid),{data:{}});
 await browser.close();
}
