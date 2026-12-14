pipeline {
    agent any
    parameters {
        stringParam('OS', '', 'OS where jenkins is running')
        stringParam('DIR_PATH', '', 'Dockerfile location')
    }
    stages {
        stage('Build') {
            steps {
                bash 
            }
        }
        stage('Run') {
            steps {
                echo 'Hello'
            }
        }
        stage('Deploy') {
            steps {
                echo 'Hello'
            }
        }
    }
}