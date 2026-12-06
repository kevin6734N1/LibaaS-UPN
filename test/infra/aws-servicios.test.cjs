const {test} = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const os = require('node:os');
const {spawnSync} = require('node:child_process');
const root = path.resolve(__dirname, '../..');
const bash = process.platform === 'win32' ? path.join(process.env.ProgramFiles || 'C:/Program Files', 'Git/bin/bash.exe') : '/bin/bash';
const posix = p => p.replaceAll('\\','/').replace(/^([a-z]):/i,(_,d)=>'/'+d.toLowerCase());

function ejecutar(script, role, backupOk=true) {
  const dir=fs.mkdtempSync(path.join(os.tmpdir(),'libaas-aws-test-'));
  try {
    const aws=path.join(dir,'aws'), bin=path.join(dir,'bin'), log=path.join(dir,'comandos.log');
    fs.mkdirSync(path.join(aws,'scripts'),{recursive:true}); fs.mkdirSync(bin);
    fs.copyFileSync(path.join(root,'deploy/aws/scripts',script),path.join(aws,'scripts',script));
    // Git Bash antepone sus binarios al PATH Windows: los mocks recuperan
    // prioridad al cargar ENV_FILE para evitar cualquier acceso real a la red.
    const envFile=path.join(dir,'app.env');
    fs.writeFileSync(envFile,`LIBAAS_NODE_ROLE=${role}\nHOSTNAME=ip-10-0-2-50\nDB_HOST=127.0.0.1\nDB_PORT=3306\nPATH="${posix(bin)}:/usr/bin:/bin"\n`);
    for(const name of ['docker-compose.app.yml','docker-compose.db.yml']) fs.writeFileSync(path.join(aws,name),'# fixture');
    const mocks={docker:'echo "docker $*" >> "$TEST_LOG"\ncase "$*" in *"inspect"*"libaas-mysql-prod"*) echo true;; *) echo healthy;; esac',nc:'exit 0',curl:'echo 200'};
    for(const [name,body] of Object.entries(mocks)) {
      fs.writeFileSync(path.join(bin,name),'#!/bin/bash\n'+body+'\n'); fs.chmodSync(path.join(bin,name),0o755);
    }
    fs.writeFileSync(path.join(aws,'scripts/backup_mysql.sh'),'#!/bin/bash\necho backup >> "$TEST_LOG"\nexit '+(backupOk?'0':'1')+'\n');
    const result=spawnSync(bash,[posix(path.join(aws,'scripts',script))],{
      encoding:'utf8',timeout:10000,env:{...process.env,PATH:posix(bin)+':/usr/bin:/bin',TEST_LOG:posix(log),ENV_FILE:posix(envFile)}
    });
    return {...result,commands:fs.existsSync(log)?fs.readFileSync(log,'utf8'):''};
  } finally {fs.rmSync(dir,{recursive:true,force:true});}
}
const options={skip:!fs.existsSync(bash)};
test('El rol db arranca libaas-mysql-prod, espera Running y falla si el contenedor no arranca',options,()=>{
  const r=ejecutar('start_services.sh','db'); assert.equal(r.status,0,r.stderr);
  assert.match(r.commands,/docker start libaas-mysql-prod/m); assert.match(r.commands,/docker inspect .*libaas-mysql-prod|Running/m); assert.doesNotMatch(r.commands,/docker-compose\.db\.yml/);
});
test('El nodo App inicia solo app y proxy con --env-file',options,()=>{
  const r=ejecutar('start_services.sh','app'); assert.equal(r.status,0,r.stderr);
  assert.match(r.commands,/docker compose -f docker-compose\.app\.yml --env-file \S+app\.env up/); assert.doesNotMatch(r.commands,/docker-compose\.db\.yml/);
});
test('Un rol inválido se rechaza antes de operar Docker',options,()=>{
  const r=ejecutar('start_services.sh','otro'); assert.notEqual(r.status,0); assert.equal(r.commands,'');
});
test('La parada App no intenta respaldar ni parar MySQL',options,()=>{
  const r=ejecutar('stop_services.sh','app'); assert.equal(r.status,0,r.stderr);
  assert.match(r.commands,/docker compose -f docker-compose\.app\.yml --env-file \S+app\.env stop/); assert.doesNotMatch(r.commands,/backup|docker-compose\.db\.yml|libaas-mysql-prod/);
});
test('La parada DB respalda antes de parar solo el contenedor MySQL',options,()=>{
  const r=ejecutar('stop_services.sh','db'); assert.equal(r.status,0,r.stderr);
  assert.match(r.commands,/^backup\ndocker stop -t 30 libaas-mysql-prod/m); assert.doesNotMatch(r.commands,/docker-compose\.(app|db)\.yml/);
});
test('Un backup fallido impide la parada del nodo DB',options,()=>{
  const r=ejecutar('stop_services.sh','db',false); assert.notEqual(r.status,0); assert.doesNotMatch(r.commands,/docker .*stop/);
});
