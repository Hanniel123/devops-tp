pipeline {
    agent any
    stages {
        stage('Build') {
            steps {
                echo 'Hello'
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