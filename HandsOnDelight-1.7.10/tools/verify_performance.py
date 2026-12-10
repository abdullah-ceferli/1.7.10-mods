"""Native GUI timings and recipe/filter regression checks, using only disposable saves."""
from pathlib import Path
import argparse,datetime,hashlib,json,os,shutil,subprocess
R=Path(__file__).resolve().parents[1]
def main():
 ap=argparse.ArgumentParser();ap.add_argument('--label',required=True);a=ap.parse_args();assert a.label in ['baseline','optimized']
 c=json.loads((R/'.toolchain/toolchain.json').read_text(encoding='utf-8'));cache=Path(c['existingGradleCache']);native=Path(c['java']).parents[3];runtime=Path(c['runtimeClasspathFile']).read_text(encoding='utf-8').strip()
 task=R/'.toolchain/performance'/datetime.datetime.now().strftime('%Y%m%d-%H%M%S-%f');run=task/'run';(run/'mods').mkdir(parents=True)
 for p in (R/'vendor').glob('*.jar'):
  if not p.name.startswith('joml-'):shutil.copy2(p,run/'mods'/p.name)
 source=R.parent/'Latest-Mods/mods/croptopia-1.7.10-4.0.1-backport.2.jar';shutil.copy2(source,run/'mods'/source.name)
 jar=R/'build/libs/handson-delight-tests.jar';shutil.copy2(jar,run/'mods'/jar.name)
 (run/'options.txt').write_text('renderDistance:3\nmaxFps:120\npauseOnLostFocus:false\nmipmapLevels:0\nclouds:false\n',encoding='utf-8')
 cp=str(native/'forge-universal.jar')+';'+str(cache/'caches/minecraft/net/minecraft/minecraft/1.7.10/minecraft-1.7.10.jar')+';'+runtime
 cmd=[c['java'],'-Xms512M','-Xmx3G','-Dhandson.qa.performance=true','-Djava.library.path='+str(cache/'caches/minecraft/net/minecraft/minecraft_natives/1.7.10'),'-cp',cp,'net.minecraft.launchwrapper.Launch','--tweakClass','cpw.mods.fml.common.launcher.FMLTweaker','--username','KitchenProfile','--version','1.7.10','--gameDir',str(run),'--assetsDir',str(cache/'caches/minecraft/assets'),'--assetIndex','1.7.10','--uuid','e3ed840c9de63dfeacfbf7dfaf270001','--accessToken','0','--userProperties','{}','--userType','legacy','--width','1100','--height','740']
 if a.label=='optimized':cmd.insert(1,'-Dhandson.qa.optimized=true')
 env=os.environ.copy();env['ALSOFT_DRIVERS']='null';print(a.label+': '+str(run),flush=True)
 with (task/'client.log').open('w',encoding='utf-8') as f:result=subprocess.run(cmd,cwd=run,env=env,stdout=f,stderr=subprocess.STDOUT,timeout=300)
 report=run/'performance-checks.txt'
 if result.returncode or not report.exists() or not report.read_text(encoding='utf-8').strip().endswith('Failed: 0'):
  print(report.read_text(encoding='utf-8') if report.exists() else 'No report');print((task/'client.log').read_text(encoding='utf-8',errors='replace')[-6000:]);raise SystemExit('Performance fixture failed')
 out=R/'docs/performance'/a.label;out.mkdir(parents=True,exist_ok=True);shutil.copy2(report,out/report.name);data=json.loads((run/'performance.json').read_text(encoding='utf-8'));data.update(label=a.label,runDirectory=str(run),testedJarSha256=hashlib.sha256((run/'mods'/jar.name).read_bytes()).hexdigest(),userWorldOpened=False,androidTested=False,benchmark='60 native GUI draws after 12 warmups; desktop timings, not Android FPS',mods={p.name:hashlib.sha256(p.read_bytes()).hexdigest() for p in (run/'mods').glob('*.jar')});(out/'performance.json').write_text(json.dumps(data,indent=2)+'\n',encoding='utf-8')
 for p in (run/'screenshots').glob('performance-*.png'):shutil.copy2(p,out/p.name)
 print(report.read_text(encoding='utf-8'),flush=True)
if __name__=='__main__':main()
