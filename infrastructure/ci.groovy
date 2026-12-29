def backendTests() {
    powershell '& ./infrastructure/verify-backend.ps1'
}

def frontendTests() {
    dir('frontend') {
        bat 'call npm ci && call npm run build && call npm test -- --watch=false'
    }
}

def checkContract() {
    dir('frontend') {
        bat 'call npm run api:check'
    }
}

return this
