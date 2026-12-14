pipeline {
    agent any

    parameters {
        stringParam(name: 'OS', defaultValue: 'Linux', description: 'OS ou tourne Jenkins (Linux ou Windows)')
        // stringParam(name: 'DIR_PATH', defaultValue: '.', description: 'Repertoire contenant le Dockerfile')
        // stringParam(name: 'SUM_PY_PATH', defaultValue: './sum.py', description: 'Chemin vers sum.py')
        // stringParam(name: 'TEST_FILE_PATH', defaultValue: './test_variables.txt', description: 'Chemin vers test_variables.txt')
    }

    environment {
        IMAGE_NAME   = 'sum-python-app'
        CONTAINER_ID = ''
        DIR_PATH = '/app'
        SUM_PY_PATH = '/app/sum.py'
        TEST_FILE_PATH = '/app/test_variables.txt'
    }

    stages {
        stage('Build') {
            steps {
                script {
                    def cmd = "docker build -t ${env.IMAGE_NAME} \"${env.DIR_PATH}\""
                    def output = ""
                    if (params.OS == 'Linux') {
                        sh cmd
                    } else {
                        bat cmd
                    }
                }
            }
        }

        stage('Run') {
            steps {
                script {
                    def cmd = "docker run -d ${env.IMAGE_NAME}"
                    def output = ""
                    def sep = '\n'
                    if (params.OS == 'Linux') {
                        output = sh(script: cmd, returnStdout: true)
                    } else {
                        output = bat(script: cmd, returnStdout: true)
                        sep = '\r?\n'
                    }
                    def lines = output.split(sep)
                    env.CONTAINER_ID = lines[-1].trim()
                }
            }
        }

        stage('Test') {
            steps {
                script {
                    def sep = '\n'
                    if (params.OS != 'Linux') {
                        sep = '\r?\n'
                    }
                    def testLines = readFile(env.TEST_FILE_PATH).split(sep)
                    for (line in testLines) {
                        def vars = line.split(' ')
                        def arg1 = vars[0]
                        def arg2 = vars[1]
                        def expected = vars[2].toFloat()
                        def output = ""
                        def cmd = "docker exec ${env.CONTAINER_ID} python3 ${env.SUM_PY_PATH} ${arg1} ${arg2}"
                        if (params.OS == 'Linux') {
                            output = sh(script: cmd, returnStdout: true)
                        } else {
                            output = bat(script: cmd, returnStdout: true)
                        }
                        def result = output.split(sep)[-1].trim().toFloat()
                        if (result == expected) {
                            echo "TEST (${arg1} + ${arg2}) PASSED"
                        } else {
                            error "TEST (${arg1} + ${arg2}) FAILED"
                        }

                    }
                }
            }
        }

        stage('Deploy') {
            steps {
                echo 'Hello'
            }
        }
    }

    post {
        always {
            echo 'Nettoyage a completer selon Etape 5'
        }
    }
}