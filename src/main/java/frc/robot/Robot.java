package frc.robot;

import edu.wpi.first.math.geometry.*;
import edu.wpi.first.wpilibj.TimedRobot;
import edu.wpi.first.wpilibj.smartdashboard.Field2d;
import edu.wpi.first.wpilibj.smartdashboard.SmartDashboard;
import gg.questnav.questnav.PoseFrame;
import gg.questnav.questnav.QuestNav;

public class Robot extends TimedRobot {
  // CHANGE THIS to your Quest's IP (the one you type before :5801)
  private static final String QUEST_IP = "10.0.0.127";

  // Robot center -> headset. Zero while hand-holding the Quest.
  private static final Transform3d ROBOT_TO_QUEST = new Transform3d();

  private final QuestNav questNav = new QuestNav();
  private final Field2d field = new Field2d();

  public Robot() {
    SmartDashboard.putData("Field", field);
    if (isSimulation()) {
      pointQuestAtThisPc();
    }
  }

  @Override
  public void robotPeriodic() {
    questNav.commandPeriodic(); // required every loop

    for (PoseFrame frame : questNav.getAllUnreadPoseFrames()) {
      if (frame.isTracking()) {
        Pose3d robotPose =
            frame.questPose3d().transformBy(ROBOT_TO_QUEST.inverse());
        field.setRobotPose(robotPose.toPose2d());
      }
    }

    SmartDashboard.putBoolean("Quest Connected", questNav.isConnected());
    SmartDashboard.putBoolean("Quest Tracking", questNav.isTracking());
  }

  @Override
  public void teleopInit() {
    // Place the robot at x=2 m, y=2 m, facing +X
    Pose3d start = new Pose3d(new Pose2d(2, 2, new Rotation2d()));
    questNav.setPose(start.transformBy(ROBOT_TO_QUEST));
  }

  /** Sends this PC's IP to QuestNav, retrying until the headset answers. */
  private static void pointQuestAtThisPc() {
    Thread thread = new Thread(() -> {
      while (true) {
        try (var socket = new java.net.DatagramSocket()) {
          // Find which of this PC's addresses reaches the Quest
          socket.connect(java.net.InetAddress.getByName(QUEST_IP), 5801);
          String pcIp = socket.getLocalAddress().getHostAddress();

          var request = java.net.http.HttpRequest
              .newBuilder(java.net.URI.create("http://" + QUEST_IP + ":5801/api/config"))
              .version(java.net.http.HttpClient.Version.HTTP_1_1)
              .timeout(java.time.Duration.ofSeconds(3))
              .header("Content-Type", "application/json")
              .POST(java.net.http.HttpRequest.BodyPublishers.ofString(
                  "{\"debugIpOverride\":\"" + pcIp + "\"}"))
              .build();
          var response = java.net.http.HttpClient.newHttpClient()
              .send(request, java.net.http.HttpResponse.BodyHandlers.ofString());
          if (response.statusCode() == 200) {
            System.out.println("Quest pointed at " + pcIp);
            return;
          }
        } catch (Exception e) {
          System.out.println("Quest not reachable yet, retrying...");
        }
        try {
          Thread.sleep(3000);
        } catch (InterruptedException e) {
          return;
        }
      }
    });
    thread.setDaemon(true);
    thread.start();
  }
}