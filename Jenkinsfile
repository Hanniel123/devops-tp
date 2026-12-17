def containerId = ''
pipeline {
    agent any

    parameters {
        string(name: 'OS', defaultValue: 'Linux', description: 'OS ou tourne Jenkins (Linux ou Windows)')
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

        stage('Docker Diagnostic') {
            steps {
                sh '''
                    echo "=== USER ==="
                    whoami

                    echo "=== GROUPS ==="
                    id

                    echo "=== SOCKET ==="
                    ls -l /var/run/docker.sock

                    echo "=== DOCKER ==="
                    docker info
                '''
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

                    env.CONTAINER_ID = "${containerId}"

                    echo "Container ID après affectation : ${env.CONTAINER_ID}"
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
                            
                            def cmd = "docker exec ${env.CONTAINER_ID} python3 ${env.SUM_PY_PATH} ${arg1} ${arg2}"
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
                if (env.CONTAINER_ID?.trim() && env.CONTAINER_ID != 'null') {
                    sh(script: "docker stop ${env.CONTAINER_ID}", returnStatus: true)
                    sh(script: "docker rm ${env.CONTAINER_ID}", returnStatus: true)
                } else {
                    echo "Aucun conteneur valide à nettoyer."
                }
            }
        }
    }
}