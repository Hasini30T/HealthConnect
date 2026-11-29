import { useEffect, useRef, useState } from "react";
import Alert from "./Alert.jsx";

function loadJitsiScript(domain) {
  return new Promise((resolve, reject) => {
    if (window.JitsiMeetExternalAPI) return resolve();
    const script = document.createElement("script");
    script.src = `https://${domain}/external_api.js`;
    script.async = true;
    script.onload = () => resolve();
    script.onerror = () => reject(new Error(`Could not load Jitsi Meet from ${domain}. Check your internet connection.`));
    document.body.appendChild(script);
  });
}

/** Embeds Jitsi Meet (iframe API). `join` is the JoinResponse of video-service. */
export default function JitsiMeeting({ join, onLeave }) {
  const containerRef = useRef(null);
  const [error, setError] = useState("");

  useEffect(() => {
    let api = null;
    let cancelled = false;

    loadJitsiScript(join.jitsiDomain)
      .then(() => {
        if (cancelled || !containerRef.current) return;
        api = new window.JitsiMeetExternalAPI(join.jitsiDomain, {
          roomName: join.roomName,
          parentNode: containerRef.current,
          width: "100%",
          height: "100%",
          userInfo: { displayName: join.displayName },
          configOverwrite: { prejoinPageEnabled: false, disableDeepLinking: true },
        });
        api.addListener("readyToClose", () => onLeave && onLeave());
      })
      .catch((e) => setError(e.message));

    return () => {
      cancelled = true;
      if (api) api.dispose();
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [join.roomName, join.jitsiDomain]);

  return (
    <>
      <Alert>{error}</Alert>
      <div className="jitsi-frame" ref={containerRef} />
      <p className="muted">
        Video not loading, or asked to log in?{" "}
        <a href={join.meetingLink} target="_blank" rel="noreferrer">
          Open the meeting in a new tab
        </a>
        . Allow camera and microphone when your browser asks.
      </p>
    </>
  );
}
