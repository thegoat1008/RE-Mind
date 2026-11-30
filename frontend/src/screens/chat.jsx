/** @jsxRuntime classic */
/** @jsx h */
/** @jsxFrag Fragment */
import { h } from '../designRuntime.jsx'
import ChatPanel from '../chat/ChatPanel.jsx'

const imgCharacter = `/assets/figma-v2/efa7a.svg`;
const imgStatusDarkBackgroundMask = `/assets/figma-v2/c9227.svg`;
const imgNetworkSignalDark = `/assets/figma-v2/4c652.svg`;
const imgWiFiSignalDark = `/assets/figma-v2/f883c.svg`;
const imgBatteryDark = `/assets/figma-v2/9efe4.svg`;
const imgTimeDarkBackgroundMask = `/assets/figma-v2/f965f.svg`;
const img941 = `/assets/figma-v2/a1382.svg`;
const imgEllipse = `/assets/figma-v2/e30d9.svg`;
const imgGroup = `/assets/figma-v2/492e0.svg`;
const imgGroup1 = `/assets/figma-v2/9a8d3.svg`;
const imgGroup2 = `/assets/figma-v2/e4e9b.svg`;
const imgGroup3 = `/assets/figma-v2/90d71.svg`;
const imgGroup4 = `/assets/figma-v2/07ec0.svg`;
function Character({ className }) {
  return <div className={className || "design-150"} data-node-id="5:332" data-name="온이 (Character)">
      <img alt="" className="design-5" src={imgCharacter} />
    </div>;
}
export default function ChatScreen() {
  return <div className="design-1" data-node-id="179:6373" data-name="09 AI 챗팅">
      <div className="design-126" data-node-id="179:6374" data-name="iPhone 16 & 17 Pro - 2">
        <div className="design-3" data-node-id="I179:6374;486:2224" data-name="Status">
          <div className="design-3" data-node-id="I179:6374;486:2225" data-name="status/dark">
            <div className="design-4" data-node-id="I179:6374;486:2226" data-name="status/dark (Background/Mask)">
              <img alt="" className="design-5" src={imgStatusDarkBackgroundMask} />
            </div>
            <div className="design-6" data-node-id="I179:6374;486:2227" data-name="status/dark">
              <div className="design-7" data-node-id="I179:6374;486:2228" data-name="Status Icons">
                <div className="design-8" data-node-id="I179:6374;486:2229" data-name="Network Signal / Dark">
                  <img alt="" className="design-5" src={imgNetworkSignalDark} />
                </div>
                <div className="design-9" data-node-id="I179:6374;486:2238" data-name="WiFi Signal / Dark">
                  <img alt="" className="design-5" src={imgWiFiSignalDark} />
                </div>
                <div className="design-10" data-node-id="I179:6374;486:2243" data-name="Battery / Dark">
                  <img alt="" className="design-5" src={imgBatteryDark} />
                </div>
              </div>
              <div className="design-11" data-node-id="I179:6374;486:2249" data-name="Time / Dark">
                <div className="design-12" data-node-id="I179:6374;486:2250" data-name="Time / Dark (Background/Mask)">
                  <img alt="" className="design-5" src={imgTimeDarkBackgroundMask} />
                </div>
                <div className="design-13" data-node-id="I179:6374;486:2251" data-name="Time / Dark">
                  <div className="design-14" data-node-id="I179:6374;486:2252" data-name="9:41">
                    <img alt="" className="design-5" src={img941} />
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
      <div className="design-151" data-node-id="179:6375" data-name="Content">
        <div className="design-152" data-node-id="179:6376" data-name="Header">
          <Character className="design-153" />
          <div className="design-154" data-node-id="179:6378" data-name="Frame">
            <p className="design-38" data-node-id="179:6379">
              온이
            </p>
            <div className="design-155" data-node-id="179:6380" data-name="Frame">
              <div className="design-156" data-node-id="179:6381" data-name="Ellipse">
                <img alt="" className="design-5" src={imgEllipse} />
              </div>
              <p className="design-157" data-node-id="179:6382">
                보호자님 곁에 있어요
              </p>
            </div>
          </div>
        </div>
        <p className="design-158" data-node-id="179:6383">
          온이는 의료 전문가를 대신하지 않아요
        </p>
        <ChatPanel />
      </div>
      <div className="design-75" data-node-id="179:6409" data-name="TabBar (앱 화면)">
        <div className="design-76" data-node-id="I179:6409;13:985" data-name="tab/home">
          <div className="design-77" data-node-id="I179:6409;13:986" data-name="icon/home">
            <div className="design-78" data-node-id="I179:6409;13:987" data-name="Group">
              <div className="design-79">
                <img alt="" className="design-28" src={imgGroup} />
              </div>
            </div>
          </div>
          <p className="design-21" data-node-id="I179:6409;13:989">
            홈
          </p>
        </div>
        <div className="design-76" data-node-id="I179:6409;13:990" data-name="tab/calendar">
          <div className="design-77" data-node-id="I179:6409;13:991" data-name="icon/calendar">
            <div className="design-80" data-node-id="I179:6409;13:992" data-name="Group">
              <div className="design-81">
                <img alt="" className="design-28" src={imgGroup1} />
              </div>
            </div>
          </div>
          <p className="design-21" data-node-id="I179:6409;13:995">
            캘린더
          </p>
        </div>
        <div className="design-76" data-node-id="I179:6409;13:996" data-name="tab/chat">
          <div className="design-77" data-node-id="I179:6409;13:997" data-name="icon/chat">
            <div className="design-82" data-node-id="I179:6409;13:998" data-name="Group">
              <div className="design-83">
                <img alt="" className="design-28" src={imgGroup2} />
              </div>
            </div>
          </div>
          <p className="design-56" data-node-id="I179:6409;13:1000">
            대화
          </p>
        </div>
        <div className="design-76" data-node-id="I179:6409;13:1001" data-name="tab/community">
          <div className="design-77" data-node-id="I179:6409;13:1002" data-name="icon/community">
            <div className="design-84" data-node-id="I179:6409;13:1003" data-name="Group">
              <div className="design-85">
                <img alt="" className="design-28" src={imgGroup3} />
              </div>
            </div>
          </div>
          <p className="design-21" data-node-id="I179:6409;13:1006">
            커뮤니티
          </p>
        </div>
        <div className="design-76" data-node-id="I179:6409;13:1007" data-name="tab/settings">
          <div className="design-77" data-node-id="I179:6409;13:1008" data-name="icon/settings">
            <div className="design-86" data-node-id="I179:6409;13:1009" data-name="Group">
              <div className="design-87">
                <img alt="" className="design-28" src={imgGroup4} />
              </div>
            </div>
          </div>
          <p className="design-21" data-node-id="I179:6409;13:1012">
            내 설정
          </p>
        </div>
      </div>
    </div>;
}
