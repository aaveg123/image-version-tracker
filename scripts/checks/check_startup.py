"""Dependency-free startup control-flow tests; Docker/Maven are simulated."""
import os, subprocess, tempfile, pathlib
script=pathlib.Path(__file__).resolve().parents[1]/'run-local.sh'
with tempfile.TemporaryDirectory() as t:
    base=pathlib.Path(t)
    log=base/'calls'
    mocks={
        'docker': '''#!/bin/bash
printf '%s|%s|%s|%s\\n' "$*" "${DOCKER_HOST:-}" "${DOCKER_CONTEXT:-}" "${DOCKER_API_VERSION:-}" >> "$MOCK_LOG"
case "$1 $2" in
'context show') echo desktop-linux;;
'context inspect') echo unix:///mock/docker.sock;;
'info ') [[ "${MOCK_INFO_FAIL:-0}" != 1 ]];;
'version --format') echo "${MOCK_BOUNDS:-1.24 1.52}";;
'compose up') [[ "${MOCK_COMPOSE_FAIL:-0}" != 1 ]];;
'compose port') echo "${MOCK_PORT:-127.0.0.1:55437}";;
*) exit 9;;
esac
''',
        'mvn': '''#!/bin/bash
printf 'maven|%s|%s|%s|%s|%s|%s|%s\\n' "$*" "$DOCKER_HOST" "$TRACKER_DOCKER_API_VERSION" "$DB_PASSWORD" "$DB_URL" "$DB_USERNAME" "${DB_BASELINE_ON_MIGRATE:-false}" >> "$MOCK_LOG"
''',
        'java': '#!/bin/bash\nexit 0\n'
    }
    for name, contents in mocks.items():
        p=base/name;p.write_text(contents);p.chmod(0o755)
    clean=('DOCKER_HOST','DOCKER_CONTEXT','DOCKER_API_VERSION','TRACKER_DOCKER_API_VERSION','DB_PASSWORD','DB_URL','DB_USERNAME','DB_BASELINE_ON_MIGRATE','TRACKER_EXTERNAL_DB','SERVER_PORT')
    env={k:v for k,v in os.environ.items() if k not in clean}
    env.update(PATH=str(base)+':'+env['PATH'],MOCK_LOG=str(log))
    def run(**kwargs):
        log.write_text('')
        r=subprocess.run(['bash',str(script)],env=env|kwargs,capture_output=True,text=True)
        return r,log.read_text()
    cases=0
    def check(ok, r, calls):
        global cases
        assert ok,(r.stdout,r.stderr,calls)
        cases+=1
    r,c=run(DOCKER_CONTEXT='desktop-linux',DOCKER_API_VERSION='1.24',DB_URL='jdbc:old',DB_BASELINE_ON_MIGRATE='true')
    check(r.returncode==0 and 'maven|spring-boot:run|unix:///mock/docker.sock|1.43|password|jdbc:postgresql://127.0.0.1:55437/image_tracker|image_user|false' in c and 'context inspect desktop-linux' in c,r,c)
    r,c=run(DOCKER_HOST='unix:///custom.sock',TRACKER_DOCKER_API_VERSION='1.42',DB_PASSWORD='test-only')
    check(r.returncode==0 and 'context inspect' not in c and '|1.42|test-only|' in c,r,c)
    r,c=run(MOCK_BOUNDS='1.44 1.53')
    check(r.returncode==0 and '|1.44|password|' in c,r,c)
    r,c=run(MOCK_BOUNDS='1.24 1.40')
    check(r.returncode==0 and '|1.40|password|' in c,r,c)
    for options in ({'MOCK_BOUNDS':'bad'}, {'MOCK_INFO_FAIL':'1'}, {'MOCK_COMPOSE_FAIL':'1'}, {'MOCK_PORT':'bad'}, {'TRACKER_DOCKER_API_VERSION':'1.12'}, {'DOCKER_HOST':'tcp://remote:2375'}, {'TRACKER_EXTERNAL_DB':'1'}):
        r,c=run(**options)
        check(r.returncode!=0 and 'maven|' not in c,r,c)
    r,c=run(TRACKER_EXTERNAL_DB='1',DB_URL='jdbc:postgresql://localhost:5432/old',DB_BASELINE_ON_MIGRATE='true',DB_USERNAME='olduser')
    check(r.returncode==0 and 'compose up' not in c and '|jdbc:postgresql://localhost:5432/old|olduser|true' in c,r,c)
    print(f'PASS: {cases} startup-script scenarios with mocked Docker/Maven commands')
