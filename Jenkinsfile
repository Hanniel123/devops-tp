def containerId = ''

pipeline {
    agent any

    parameters {
        string(name: 'OS', defaultValue: 'Linux', description: 'OS ou tourne Jenkins (Linux ou Windows)')
    }

    environment {
        IMAGE_NAME   = 'sum-python-app'
        DIR_PATH = '/app'
        SUM_PY_PATH = '/app/sum.py'
        TEST_FILE_PATH = 'test_variables.txt'
    }

    stages {
        stage('Build') {
            steps {
                script {
                    def cmd = "docker build -t ${env.IMAGE_NAME} ."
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
                    containerId = sh(
                        script: "docker run -d ${env.IMAGE_NAME}",
                        returnStdout: true
                    ).trim()

                    echo "Output : ${containerId}"

                    echo "Container ID après affectation : ${containerId}"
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
                        if (line.trim()) { // Evite de planter sur une ligne vide
                            def vars = line.trim().split(' ')
                            def arg1 = vars[0]
                            def arg2 = vars[1]
                            def expected = vars[2].toFloat()
                            
                            def cmd = "docker exec ${containerId} python3 ${env.SUM_PY_PATH} ${arg1} ${arg2}"
                            def output = ""
                            if (params.OS == 'Linux') {
                                output = sh(script: cmd, returnStdout: true)
                            } else {
                                output = bat(script: cmd, returnStdout: true)
                            }
                            
                            def result = output.split(sep)[-1].trim().toFloat()
                            if (result == expected) {
                                echo "TEST (${arg1} + ${arg2}) PASSED"
                            } else {
                                error "TEST (${arg1} + ${arg2}) FAILED : attendu ${expected}, obtenu ${result}"
                            }
                        }
                    }
                }
            }
        }
     stage('Deploy') {
            steps {
                script {
                    withCredentials([usernamePassword(credentialsId: 'dockerhub-credentials', usernameVariable: 'USER', passwordVariable: 'PASS')]) {
                        def loginCmd = "docker login -u ${USER} -p ${PASS}"
                        def tagCmd   = "docker tag ${env.IMAGE_NAME} ${env.DOCKERHUB_USER}/${env.IMAGE_NAME}:latest"
                        def pushCmd  = "docker push ${env.DOCKERHUB_USER}/${env.IMAGE_NAME}:latest"
                        
                        if (params.OS == 'Linux') {
                            sh loginCmd
                            sh tagCmd
                            sh pushCmd
                        } else {
                            bat loginCmd
                            bat tagCmd
                            bat pushCmd
                        }
                    }
                }
            }
        }
    }

    post {
        always {
            script {
                if (containerId?.trim() && containerId != 'null') {
                    sh(script: "docker stop ${containerId}", returnStatus: true)
                    sh(script: "docker rm ${containerId}", returnStatus: true)
                } else {
                    echo "Aucun conteneur valide à nettoyer."
                }
            }
        }
    }
}