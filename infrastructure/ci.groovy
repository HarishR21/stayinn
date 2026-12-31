def configure(p) {
    def custom = p.RUN_MODE == 'CUSTOM'
    def rollback = p.RUN_MODE == 'ROLLBACK'
    def deploy = custom ? p.DEPLOY_APPLICATION : p.RUN_MODE == 'DEPLOY'
    def push = custom ? p.PUSH_IMAGES : p.RUN_MODE in ['PUBLISH','DEPLOY']
    def existing = custom && p.USE_EXISTING_IMAGES
    def build = !(p.RUN_MODE in ['VERIFY','ROLLBACK'])
    def actions = []
    def limits = [BUILD_TIMEOUT_MINUTES:[1,240], HEALTH_TIMEOUT_SECONDS:[30,1800],
                  SEED_GUEST_COUNT:[10,1000], SEED_BOOKING_COUNT:[120,5000]]
    ['MAX_BACKEND_FAILURES','MAX_FRONTEND_FAILURES','MAX_E2E_FAILURES','MAX_TOTAL_FAILURES',
     'MAX_HIGH','MAX_CRITICAL'].each { limits[it] = [0,100000] }
    ['MIN_BACKEND_BUSINESS','MIN_BACKEND_OVERALL','MIN_FRONTEND_BUSINESS'].each { limits[it] = [0,100] }
    limits.each { name, range ->
        if (!(p[name] ==~ /[0-9]{1,6}/) || !(p[name].toInteger() in range[0]..range[1])) {
            error "Check ${name}, expected ${range}"
        }
    }
    if (p.EXISTING_IMAGE_TAG && !(p.EXISTING_IMAGE_TAG ==~ /[a-z0-9][a-z0-9_.-]{0,100}/)) {
        error 'Invalid image tag'
    }
    if (p.EXISTING_IMAGE_TAG && !existing && !rollback) { error 'Select USE_EXISTING_IMAGES or ROLLBACK' }
    if (!deploy && !custom && p.SEED_MODE != 'NONE') { error 'Seeding requires DEPLOY or CUSTOM' }
    if (custom && !p.RUN_MIGRATIONS && p.SEED_MODE == 'RESET_AND_SEED') { error 'Reset requires migrations' }
    if (rollback) { return ['rollback','backup','smoke','recover','target'] }
    if (!custom || p.RUN_BACKEND_TESTS) { actions << 'unit' }
    if (!custom || p.RUN_INTEGRATION_TESTS) { actions << 'integration' }
    if (actions) { actions << 'backend' }
    if (!custom || p.RUN_FRONTEND_TESTS) { actions << 'frontend' }
    if (!custom || p.RUN_CONTRACT_CHECK) { actions << 'contract' }
    if (!custom || p.RUN_DEPENDENCY_SCAN) { actions << 'dependencies' }
    if (!custom || p.RUN_SECRET_SCAN) { actions << 'secrets' }
    if (build) {
        if (existing) {
            if (!p.EXISTING_IMAGE_TAG || push) { error 'Supply an existing tag and disable PUSH_IMAGES' }
            actions << 'existing'
        } else {
            if (!custom || p.BUILD_BACKEND_IMAGE) { actions << 'buildBackend' }
            if (!custom || p.BUILD_FRONTEND_IMAGE) { actions << 'buildFrontend' }
        }
        def pair = existing || (actions.contains('buildBackend') && actions.contains('buildFrontend'))
        if (existing || actions.contains('buildBackend') || actions.contains('buildFrontend')) { actions << 'images' }
        if (!custom || p.RUN_IMAGE_SCAN) {
            if (!actions.contains('images')) { error 'Image scan needs a build or existing tag' }
            actions << 'scanImages'
        }
        if (!custom || p.RUN_E2E_TESTS) { actions << 'browser' }
        if ((deploy || push || actions.contains('browser')) && !pair) { error 'Select a complete image pair' }
    }
    if (actions.any { !(it in ['images','existing','scanImages']) } || (existing && p.REVISION)) { actions << 'source' }
    if (!custom || p.CHECK_COVERAGE) { actions << 'coverage' }
    if (push) { actions << 'push' }
    if (deploy) { actions << 'deploy' }
    if (deploy || p.SEED_MODE != 'NONE' || (custom && p.RUN_SMOKE_TESTS)) {
        actions << 'target'
        if (!custom || p.RUN_SMOKE_TESTS) { actions << 'smoke' }
        if (!custom || p.AUTO_ROLLBACK) { actions << 'recover' }
        if (!custom || p.BACKUP_DATABASE || p.SEED_MODE == 'RESET_AND_SEED') { actions << 'backup' }
        if (!custom && deploy) { actions << 'stable' }
    }
    if (!actions.any { it in ['source','images','target'] }) { error 'Select at least one operation' }
    return actions
}

def runStep(String action) {
    powershell "& ./control/infrastructure/pipeline.ps1 -Action ${action}"
    if (action == 'checkout') {
        currentBuild.description = "${params.BRANCH} ${readFile('evidence/revision.txt').trim()} / ${params.TARGET_ENV}"
    }
}

def tests(plan) {
    def suites = ['backend','frontend'].findAll { plan.contains(it) }
    def branches = [:]
    suites.each { suite -> branches[suite] = { runStep(suite) } }
    branches.failFast = params.RUN_MODE == 'CUSTOM' && params.FAIL_FAST
    try {
        parallel branches
    } finally {
        results(suites.findAll { fileExists("evidence/${it}") })
    }
}

def results(suites) {
    int failed = 0
    boolean over = false
    def custom = params.RUN_MODE == 'CUSTOM'
    suites.each { suite ->
        def report = junit testResults: "evidence/${suite}/*.xml", skipMarkingBuildUnstable: true
        if (report.totalCount <= report.skipCount) { error "No executed tests in ${suite}" }
        def limit = suite == 'browser' ? 'MAX_E2E_FAILURES' : "MAX_${suite.toUpperCase()}_FAILURES".toString()
        failed += report.failCount
        if (report.failCount > (custom ? params[limit].toInteger() : 0)) { over = true }
    }
    env.TEST_FAILURE_COUNT = ((env.TEST_FAILURE_COUNT ?: '0').toInteger() + failed).toString()
    if (env.TEST_FAILURE_COUNT.toInteger() > (custom ? params.MAX_TOTAL_FAILURES.toInteger() : 0)) { over = true }
    if (over) {
        if (!custom || !params.CONTINUE_ON_TEST_FAILURE) { error 'Test failure limit exceeded' }
        currentBuild.result = 'FAILURE'
        echo 'CUSTOM will continue despite failed tests'
    } else if (failed) { unstable('Test failures within CUSTOM tolerance') }
}

def publish(String action) {
    withCredentials([usernamePassword(credentialsId: 'dockerhub-credentials',
                                      usernameVariable: 'HUB_USER', passwordVariable: 'HUB_TOKEN')]) {
        runStep(action)
    }
}

return this
