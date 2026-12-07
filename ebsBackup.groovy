pipeline {
    agent { label 'build-server' }

    triggers {
        // Runs automatically every night at 2:00 AM
        cron('0 2 * * *')
    }

    parameters {
        choice(
            name: 'AWS_REGION',
            choices: [
                'us-east-1',
                'us-east-2',
                'us-west-1',
                'us-west-2',
                'ap-south-1',
                'ap-southeast-1',
                'eu-west-1',
                'eu-central-1'
            ],
            description: 'Select the AWS Region containing EBS volumes tagged Backup=true'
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