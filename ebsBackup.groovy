pipeline {
    agent { label 'amazon-linux' }

    triggers {
        // Runs automatically every night at 2:00 AM
        cron('0 2 * * *')
    }

    parameters {
        string(
            name: 'AWS_REGION',
            defaultValue: 'ap-south-1',
            description: 'AWS Region containing EBS volumes tagged Backup=true'
        )
        string(
            name: 'RETENTION_DAYS',
            defaultValue: '7',
            description: 'Delete automated snapshots older than this many days (set to 0 to test cleanup immediately)'
        )
        booleanParam(
            name: 'DRY_RUN',
            defaultValue: true,
            description: 'Preview changes with --check before creating/deleting real snapshots'
        )
    }

    environment {
        CHECK_FLAG = "${params.DRY_RUN ? '--check' : ''}"
    }

    stages {
        stage('Checkout Code') {
            steps {
                checkout scm
            }
        }

        stage('Run Disk Health & EBS Snapshot Playbook') {
            steps {
                sh """
                    ansible-playbook ebs_backup_manager.yml \
                    ${env.CHECK_FLAG} \
                    -e "region=${params.AWS_REGION}" \
                    -e "retention=${params.RETENTION_DAYS}"
                """
            }
        }
    }

    post {
        success {
            echo "EBS Backup & Disk Health check completed cleanly in ${params.AWS_REGION}!"
        }
        failure {
            echo "Job failed! Either disk/inode threshold exceeded or AWS API permissions failed."
        }
    }
}