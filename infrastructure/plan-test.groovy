// Standalone Groovy checks from the repository root. No Jenkins, network or Docker calls.
def shell = new GroovyShell()
def job = shell.parse(new File('infrastructure/Jenkinsfile.dev'))
def defaults = [:]
job.binding.pipeline = { pipeline ->
    pipeline.delegate = new Expando(
        agent: { ignored -> }, options: { ignored -> }, stages: { ignored -> }, post: { ignored -> },
        parameters: { block ->
            def param = { Map spec -> defaults[spec.name] = spec.choices ? spec.choices[0] : spec.defaultValue }
            block.delegate = new Expando(choice:param, string:param, booleanParam:param, gitParameter:param)
            block()
        })
    pipeline()
}
job.run()
def ci = shell.evaluate(new File('infrastructure/ci.groovy'))
ci.binding.error = { message -> throw new IllegalArgumentException(message) }
def plan = { mode, overrides = [:] -> ci.configure(defaults + [RUN_MODE:mode] + overrides) }
assert defaults.RUN_MODE == 'VERIFY'
assert plan('VERIFY').containsAll(['unit','integration','frontend','contract','secrets','dependencies','coverage'])
assert !plan('VERIFY').contains('images')
assert plan('BUILD').containsAll(['images','scanImages','browser'])
assert !plan('BUILD').contains('push')
assert plan('PUBLISH').contains('push') && !plan('PUBLISH').contains('target')
assert plan('DEPLOY',[RUN_BACKEND_TESTS:false,RUN_IMAGE_SCAN:false]).containsAll(
    ['unit','scanImages','deploy','smoke','backup','recover','stable'])
assert plan('ROLLBACK') == ['rollback','backup','smoke','recover','target']
def off = defaults.findAll { key,value -> value instanceof Boolean }.collectEntries { key,value -> [(key):false] }
assert plan('CUSTOM',off+[RUN_SMOKE_TESTS:true]) == ['target','smoke']
assert plan('CUSTOM',off+[RUN_BACKEND_TESTS:true]) == ['unit','backend','source']
assert plan('CUSTOM',off+[USE_EXISTING_IMAGES:true,EXISTING_IMAGE_TAG:'stable',DEPLOY_APPLICATION:true,TARGET_ENV:'HOSTED']) ==
    ['existing','images','deploy','target']
assert plan('CUSTOM',off+[RUN_MIGRATIONS:true,SEED_MODE:'RESET_AND_SEED']) == ['target','backup']
for (bad in [off, off+[PUSH_IMAGES:true], off+[RUN_E2E_TESTS:true], off+[USE_EXISTING_IMAGES:true],
             [MIN_FRONTEND_BUSINESS:'101'],[BUILD_TIMEOUT_MINUTES:'-1'],[MAX_HIGH:'x']]) {
    try { plan('CUSTOM',bad); assert false : bad } catch (IllegalArgumentException expected) { }
}
ci.binding.env = [:]
ci.binding.params = defaults + [RUN_MODE:'CUSTOM', MAX_BACKEND_FAILURES:'2', MAX_TOTAL_FAILURES:'2']
ci.binding.currentBuild = [result:'SUCCESS']
ci.binding.unstable = { message -> ci.binding.currentBuild.result = 'UNSTABLE' }
ci.binding.echo = { message -> }
ci.binding.junit = { Map options -> [totalCount:10,skipCount:0,failCount:options.testResults.contains('backend') ? 2 : 1] }
ci.results(['backend'])
assert ci.binding.currentBuild.result == 'UNSTABLE'
try { ci.results(['frontend']); assert false } catch (IllegalArgumentException expected) { }
ci.binding.params.CONTINUE_ON_TEST_FAILURE = true
ci.results(['browser'])
assert ci.binding.currentBuild.result == 'FAILURE'
ci.binding.params.RUN_MODE = 'DEPLOY'
try { ci.results(['backend']); assert false } catch (IllegalArgumentException expected) { }
println 'Six modes, invalid combinations and test failure thresholds passed'
