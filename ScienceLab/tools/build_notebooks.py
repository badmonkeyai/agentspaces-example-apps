#!/usr/bin/env python3
"""Package the editable cells into the console's existing notebook/project formats."""
# Copyright 2026 Bad Monkey, Inc. Apache-2.0.
import json
from pathlib import Path
import uuid
ROOT = Path(__file__).resolve().parents[1]
IDS = uuid.UUID('4dbf8e67-742a-4cc7-98e7-676ed6ba4550')
def uid(key): return str(uuid.uuid5(IDS, key))
def markdown(key, title, source):
    return dict(id=uid(key), kind='markdown', title=title, enabled=True, source=source)
def code(key, title, file, language='groovy', role='action'):
    return dict(id=uid(key), kind='code', title=title, enabled=True, role=role,
                language=language, source=(ROOT/'cells'/file).read_text())

def build():
    descriptions = [
      ('01-data','Groovy · Data desk','raw','sciencelab.Reading',[],[
        markdown('data-intro','Welcome to ScienceLab', '# ScienceLab · 1 of 4: Data desk (Groovy)\nCan temperature explain a building’s hourly energy use? Run this notebook first. It generates 120 deterministic synthetic readings, including six labelled sensor faults. No external data or API keys.\n\nOpen all four tabs with `project.json`, then use **Run notebook** in order: Data → Features → Model → Report. Each tab owns a separate worker JVM and peer; they exchange data and requests over AgentSpaces, not shared variables. Opening the project executes nothing.'),
        code('data-protocol','Shared wire contracts','protocol.groovy',role='setup'),
        markdown('data-generate-note','Objects and SQL', '## Observe the data\nRun the generator and inspect its returned map in **Result/Objects**. Select **sciencelab → raw → Reading** to browse the typed rows. The next cell uses the already-bundled DuckDB engine for a quality-count table. Its database is local to this cell, and closes after the query. The faulty 999°C readings should be conspicuous in the chart.'),
        code('data-generate','Generate seeded readings','data/generate.groovy'),
        code('data-audit','Audit with DuckDB SQL','data/audit.groovy'),
        code('data-chart','Plot the raw readings','data/chart.groovy'),
        markdown('data-pub-note','Publish a dataset', '## Make the dataset available\nThe **Publish** cell hosts a managed query worker and signed **AssetCard**. Keep it active while the next notebook runs. Inspect it in **Fleet → Cards** and **Space Details → Publications**. A request returns a frozen snapshot with a revision; browsing the raw space is separate from querying this service. Stop the Publish cell to release its worker; cached cards expire by lease.'),
        code('data-publish','Publish readings AssetCard','data/publish.groovy',role='publish'),
      ]),
      ('02-features','Clojure · Feature bench','features','sciencelab.Feature',[{'asset':'science-readings'}],[
        markdown('features-intro','Functional data preparation', '# ScienceLab · 2 of 4: Feature bench (Clojure)\nRun Data first and leave its Publish cell active. This notebook discovers the raw AssetCard, sends a correlated request, rejects the six faulty readings and assigns a chronological train/holdout split.\n\nThe first setup cell is Groovy because it declares the same wire records independently in each worker. All analysis and publication cells here are Clojure. The **Language** menu shows the language of each cell; switching it does not translate code.'),
        code('features-protocol','Shared wire contracts (Groovy setup)','protocol.groovy',role='setup'),
        code('features-prepare','Query, validate and prepare features','features/prepare.clj','clojure'),
        markdown('features-inspect','Inspect acceptance and rejection', '## Make the transformation visible\nExpect **114 accepted**, **6 rejected**, **76 training** and **38 holdout** rows. `filterv`, `mapv`, `sort-by` and `frequencies` express the transformation directly. Use **Shift+Enter** to run a cell and advance. Insert a Markdown cell to note why a record was rejected.\n\nBrowse the typed `features` space and inspect a row. The split uses hour < 80 for training; no target or fitted statistic from holdout goes into training.'),
        code('features-chart','Plot valid temperature against energy','features/chart.clj','clojure'),
        code('features-publish','Publish features AssetCard','features/publish.clj','clojure','publish'),
      ]),
      ('03-model','Clojure · Model bench','evaluation','sciencelab.Evaluation',[{'asset':'science-features'}],[
        markdown('model-intro','Train, evaluate, serve', '# ScienceLab · 3 of 4: Model bench (Clojure)\nRun Features first. Fit **energy = intercept + slope × temperature** using training rows only. Compare chronological holdout RMSE with a baseline that always predicts the training mean. All fitting arithmetic is visible; no hidden model service or vendor API.\n\nThis one-building synthetic study is a teaching experiment, not evidence that the relationship generalizes to other buildings, seasons or operating conditions.'),
        code('model-protocol','Shared wire contracts (Groovy setup)','protocol.groovy',role='setup'),
        code('model-train','Fit OLS and evaluate the untouched holdout','model/train.clj','clojure'),
        code('model-chart','Compare model and baseline RMSE','model/chart.clj','clojure'),
        markdown('model-pub-note','Publish a non-LLM model', '## A ModelCard can describe numerical inference\nPublish captures the fitted coefficients and starts the console’s existing managed typed request handler. The card advertises the input/output types and revision route. Only temperature is an inference input; observed energy remains a training/evaluation target.\n\nInspect `evaluation` for every actual value, prediction and residual. Inspect **Publications** to find the running provider. Rerunning training replaces browsable evaluation rows; rerun Publish explicitly to activate the new fit. Editing source alone never changes a live model.'),
        code('model-publish','Publish temperature regression ModelCard','model/publish.clj','clojure','publish'),
      ]),
      ('04-report','Groovy · Report desk','evaluation','sciencelab.Evaluation',[{'asset':'science-features'},{'model':'science-energy-ols'}],[
        markdown('report-intro','Compose services from another tab', '# ScienceLab · 4 of 4: Report desk (Groovy)\nRun Model first and leave upstream Publish cells active. This peer has no fitted coefficients and no training state. It discovers the features AssetCard and regression ModelCard, queries the dataset and asks the remote Clojure model about 18, 24 and 30°C.\n\nRequests have unique IDs and replies must match. The report checks that the feature revision matches the version used to train the model, rather than silently mixing experiments.'),
        code('report-protocol','Shared wire contracts','protocol.groovy',role='setup'),
        code('report-assemble','Discover, query and call the remote model','report/assemble.groovy'),
        code('report-chart','Render the scenario chart with XChart','report/chart.groovy'),
        code('report-publish','Publish the HTML report AppCard','report/publish.groovy',role='publish'),
        markdown('report-tour','Finish the notebook tour', '## Keep exploring\n- Open the Publish result’s loopback URL to see the escaped HTML snapshot. It embeds its chart and provider/evaluation provenance.\n- Use **Print / export all notebooks as HTML** for a four-chapter presentation. **Project ZIP** preserves source, languages and peer configurations, not a running heap.\n- Watch **Events** while re-running remote inference. Local Variables are not a cross-tab communication channel; Clojure values appear in Result/Objects.\n- Stop Model’s Publish cell, then try assembly. A stale card or timeout is not a successful result. Restart Publish and rerun Report after discovery settles.\n- Re-run Data → Features → Model → Report to replace snapshots consistently. Refreshing Data or Features alone intentionally makes Report reject a mismatched model.\n- **Share / Join share** can share notebook source; **Follow author** follows edits. Source sharing and data-group connection are separate states; receiving source never runs it.\n- Close or force-stop a worker to explore tab isolation. Sibling workers survive, but the closed notebook’s providers stop. Reset Context requires rerunning its setup and preparation cells.'),
      ])]
    entries=[]
    for i,(slug,title,space,type_,inputs,blocks) in enumerate(descriptions):
        config={'agentspaces':{'bind':f'127.0.0.1:{7921+i}','tick-millis':200,
                'security':{'profile':'dev-local'},'groups':[{'name':'sciencelab','founding':'science-lab-synthetic-v1',
                **({'seeds':['127.0.0.1:7921']} if i else {}),
                'spaces':[{'name':s,'settle-window-millis':100} for s in ['raw','features','evaluation','requests','data']]}]}}
        # JSON is a valid YAML 1.2 document and accepted by the existing YAML loader.
        (ROOT/f'{slug}.yaml').write_text('# Local development only: unencrypted loopback TCP.\n'+json.dumps(config,indent=2)+'\n')
        doc={'formatVersion':1,'id':uid(slug),'title':'ScienceLab · '+title,
             'session':{'configRef':f'{slug}.yaml','defaultGroup':'sciencelab'},'blocks':blocks,
             'publication':{'kind': 'model' if i==2 else 'app' if i==3 else 'asset'},
             'layout':{'mode':'stack','language':'clojure' if i in (1,2) else 'groovy',
                       'explorerVisible':True,'workbenchVisible':True,
                       'browser':{'group':'sciencelab','space':space,'type':type_},'spaceTypes':{space:type_},
                       'serve':{'waitFor':[dict(group='sciencelab',timeoutSeconds=30,**x) for x in inputs]}}}
        file=f'{slug}.agconsole.json';(ROOT/file).write_text(json.dumps(doc,indent=2,ensure_ascii=False)+'\n')
        entries.append({'path':file,'document':doc,'configuration':config})
    project={'projectVersion':1,'title':'ScienceLab','workspaceLocation':'.','notebooks':entries,
             'activeNotebook':0,'layout':{'left':True,'right':True,'bottom':True},
             'files':sorted(str(p.relative_to(ROOT)) for p in ROOT.rglob('*') if p.is_file()
                            and 'target' not in p.relative_to(ROOT).parts and '__pycache__' not in p.parts
                            and not any(part.startswith('.') for part in p.relative_to(ROOT).parts)
                            and not p.name.endswith('.recovery')
                            and p.name not in ('project.json','.gitignore'))}
    (ROOT/'project.json').write_text(json.dumps(project,indent=2,ensure_ascii=False)+'\n')
if __name__=='__main__': build()
