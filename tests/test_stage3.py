"""Pakartojamas III etapo bandymas: Java 21 ir Python 3, be papildomų bibliotekų."""
import os
import socket
import subprocess
import tempfile
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
A, B, V = 'pcstart-demo-key', 'buildlab-demo-key', 'pcstart-viewer-key'

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None

opener = urllib.request.build_opener(NoRedirect())

def request(port, path, key=None, fields=None, cookie=None):
    headers = {}
    if key: headers['Authorization'] = 'Bearer ' + key
    if cookie: headers['Cookie'] = cookie
    data = None if fields is None else urllib.parse.urlencode(fields).encode()
    req = urllib.request.Request(f'http://127.0.0.1:{port}{path}', data=data, headers=headers)
    try:
        response = opener.open(req, timeout=5)
    except urllib.error.HTTPError as error:
        response = error
    with response:
        return response.status, response.read().decode(), response.headers

def check(name, condition):
    if not condition: raise AssertionError(name)
    print('[OK] ' + name, flush=True)

def get_port():
    with socket.socket() as sock:
        sock.bind(('127.0.0.1', 0))
        return sock.getsockname()[1]

def start(port, directory):
    env = os.environ.copy()
    env.update(PCBUILDER_DATA=str(directory), PCBUILDER_PORT=str(port), PCBUILDER_HOST='127.0.0.1',
               PCBUILDER_SECRET='stage3-test-shared-secret', PCSTART_ADMIN_KEY=A, BUILDLAB_ADMIN_KEY=B,
               PCSTART_VIEWER_KEY=V, BUILDLAB_VIEWER_KEY='buildlab-viewer-key')
    process = subprocess.Popen(['java', '--add-modules', 'jdk.httpserver', '-cp', str(ROOT/'out'), 'Main', '--no-browser'],
                               cwd=ROOT, env=env, stdout=subprocess.DEVNULL)
    for _ in range(100):
        if process.poll() is not None: raise RuntimeError('Serveris sustojo')
        try:
            if request(port, '/')[0] == 200: return process
        except OSError: pass
        time.sleep(.1)
    process.terminate(); process.wait()
    raise RuntimeError('Serveris nepasileido')

def stop(process):
    if process.poll() is None:
        process.terminate(); process.wait(timeout=10)

def main():
    (ROOT/'out').mkdir(exist_ok=True)
    subprocess.run(['javac', '-encoding', 'UTF-8', '--add-modules', 'jdk.httpserver', '-d', str(ROOT/'out'),
                    *map(str, sorted((ROOT/'src').glob('*.java'))), str(ROOT/'tests'/'Tests.java')], check=True)
    print('Java:', flush=True); subprocess.run(['java', '-version'], check=True, stderr=subprocess.STDOUT)
    with tempfile.TemporaryDirectory(prefix='pcbuilder-stage3-') as directory:
        p1, p2 = get_port(), get_port()
        while p2 == p1: p2 = get_port()
        processes = []
        try:
            processes.append(start(p1, directory)); processes.append(start(p2, directory))
            print('Aplinka: du atskiri JVM procesai, bendra laikina saugykla, pradinis limitas 10000 EUR.')
            form = {'budget': '1000', 'purpose': 'gaming', 'preferred': ''}
            # Pagrindinis atributas: saugumas. Tikslas 10/10 patikru.
            print('SAUGUMAS')
            check('S1: be rakto API -> 401', request(p1, '/api/build?id=pcstart-001')[0] == 401)
            check('S2: neteisingas raktas -> 401', request(p1, '/api/build?id=pcstart-001', 'bad')[0] == 401)
            check('S3: PCStart savo irasas -> 200', request(p1, '/api/build?id=pcstart-001', A)[0] == 200)
            before = request(p1, '/api/build?id=buildlab-001', B)[1]
            check('S4: PCStart svetimas GET -> 404', request(p1, '/api/build?id=buildlab-001', A)[0] == 404)
            check('S5: PCStart svetimas POST -> 404', request(p1, '/api/rename', A, {'id':'buildlab-001','label':'Pakeistas'})[0] == 404)
            check('S6: BuildLab irasas nepakito', request(p2, '/api/build?id=buildlab-001', B)[1] == before)
            check('S7: VIEWER savo GET -> 200', request(p1, '/api/build?id=pcstart-001', V)[0] == 200)
            check('S8: VIEWER savo POST rename -> 403', request(p1, '/api/rename', V, {'id':'pcstart-001','label':'Pakeistas'})[0] == 403)
            check('S9: VIEWER settings ir recommend -> 403', request(p1, '/api/settings', V, {'maxBudget':'800'})[0] == 403 and request(p1, '/api/recommend', V, form)[0] == 403)
            code, _, headers = request(p1, '/login', fields={'key':V}); cookie = headers['Set-Cookie'].split(';')[0]
            forged = cookie.replace('.VIEWER.', '.ADMIN.')
            check('S10: pakeista slapuko role -> 401', code == 303 and request(p2, '/api/build?id=pcstart-001', cookie=forged)[0] == 401)
            print('SAUGUMAS: 10/10')
            print('SAAS / NUSTATYMAI')
            a = request(p1, '/api/recommend', A, form); b = request(p1, '/api/recommend', B, form)
            check('C1: pries pakeitima PCStart 965 EUR / 84.0', a[0] == 201 and 'price=965\nscore=84.0' in a[1])
            assert b[0] == 201
            print('BuildLab pries: ' + ', '.join(x for x in b[1].splitlines() if x.startswith(('price=','score='))))
            check('C2: ADMIN gali pervadinti savo irasa -> 200', request(p1, '/api/rename', A, {'id':'pcstart-001','label':'Naujas pavadinimas'})[0] == 200)
            check('C3: ADMIN nustato PCStart 800 EUR -> 200', request(p1, '/api/settings', A, {'maxBudget':'800'})[:2] == (200,'maxBudget=800'))
            after = request(p2, '/api/recommend', A, form); other = request(p2, '/api/recommend', B, form)
            check('C4: ta pati PCStart ivestis -> 786 EUR / 65.7', after[0] == 201 and 'price=786\nscore=65.7' in after[1])
            check('C5: BuildLab limitas 10000 ir rezultatas nepakito', request(p2,'/api/settings', B)[:2] == (200,'maxBudget=10000') and [x for x in b[1].splitlines() if x.startswith(('price=','score='))] == [x for x in other[1].splitlines() if x.startswith(('price=','score='))])
            check('C6: pirmame procese gautas slapukas veikia antrame', request(p2,'/api/build?id=pcstart-001',cookie=cookie)[0] == 200)
            print('SAAS: 6/6')
            # Atskiras atributas: išliekamumas / atkūrimas po proceso restarto.
            print('PATIKIMUMAS (ISLIEKAMUMAS)')
            saved_id = after[1].splitlines()[0].split('=',1)[1]
            check('R1: antrame procese sukurtas irasas skaitomas pirmame', request(p1, '/api/build?id='+saved_id, A)[:2] == (200,after[1]))
            stop(processes[0]); stop(processes[1]); processes.clear()
            processes.append(start(p1, directory))
            check('R2: po abieju procesu restarto isliko irasas ir pavadinimas', request(p1, '/api/build?id='+saved_id, A)[:2] == (200,after[1]) and 'label=Naujas pavadinimas' in request(p1,'/api/build?id=pcstart-001', A)[1])
            check('R3: po restarto limitas 800 ir nauja rekomendacija 786', request(p1,'/api/settings',A)[:2] == (200,'maxBudget=800') and 'price=786\nscore=65.7' in request(p1,'/api/recommend',A,form)[1])
            print('PATIKIMUMAS: 3/3')
            print('III ETAPO BANDYMAI: 19/19')
        finally:
            for process in processes: stop(process)

if __name__ == '__main__': main()
