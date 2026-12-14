/** @jsxRuntime classic */
/** @jsx h */
/** @jsxFrag Fragment */
import { useContext } from 'react'
import { h, Fragment, DesignContext } from '../designRuntime.jsx'
import { localDate } from '../calendarData.js'

const imgStatusDarkBackgroundMask = `/assets/figma-v2/c9227.svg`;
const imgNetworkSignalDark = `/assets/figma-v2/4c652.svg`;
const imgWiFiSignalDark = `/assets/figma-v2/f883c.svg`;
const imgBatteryDark = `/assets/figma-v2/9efe4.svg`;
const imgTimeDarkBackgroundMask = `/assets/figma-v2/f965f.svg`;
const img941 = `/assets/figma-v2/a1382.svg`;
const imgIconChevL = `/assets/figma-v2/e499a.svg`;
const imgIconChevR = `/assets/figma-v2/0dd52.svg`;
const imgFrame = `/assets/figma-v2/78f72.svg`;
const imgFrame1 = `/assets/figma-v2/16e58.svg`;
const imgFrame2 = `/assets/figma-v2/52de6.svg`;
const imgFrame3 = `/assets/figma-v2/18ef4.svg`;
const imgPill = `/assets/figma-v2/pill-white-calendar.svg`;
const imgCheck = `/assets/figma-v2/2cc00.svg`;
const imgPlus = `/assets/figma-v2/096a7.svg`;
const imgCheck1 = `/assets/figma-v2/58710.svg`;
const imgGroup = `/assets/figma-v2/d539c.svg`;
const imgIconPlus = `/assets/figma-v2/caf6b.svg`;
const imgGroup1 = `/assets/figma-v2/15af7.svg`;
const imgGroup2 = `/assets/figma-v2/492e0.svg`;
const imgGroup3 = `/assets/figma-v2/b119d.svg`;
const imgGroup4 = `/assets/figma-v2/acaf5.svg`;
const imgGroup5 = `/assets/figma-v2/a95ec.svg`;
const imgGroup6 = `/assets/figma-v2/07ec0.svg`;
export default function Component08() {
  const app = useContext(DesignContext)
  return <div className="design-1" data-node-id="179:6453" data-name="08 캘린더">
      <div className="design-126" data-node-id="179:6454" data-name="iPhone 16 & 17 Pro - 2">
        <div className="design-3" data-node-id="I179:6454;486:2224" data-name="Status">
          <div className="design-3" data-node-id="I179:6454;486:2225" data-name="status/dark">
            <div className="design-4" data-node-id="I179:6454;486:2226" data-name="status/dark (Background/Mask)">
              <img alt="" className="design-5" src={imgStatusDarkBackgroundMask} />
            </div>
            <div className="design-6" data-node-id="I179:6454;486:2227" data-name="status/dark">
              <div className="design-7" data-node-id="I179:6454;486:2228" data-name="Status Icons">
                <div className="design-8" data-node-id="I179:6454;486:2229" data-name="Network Signal / Dark">
                  <img alt="" className="design-5" src={imgNetworkSignalDark} />
                </div>
                <div className="design-9" data-node-id="I179:6454;486:2238" data-name="WiFi Signal / Dark">
                  <img alt="" className="design-5" src={imgWiFiSignalDark} />
                </div>
                <div className="design-10" data-node-id="I179:6454;486:2243" data-name="Battery / Dark">
                  <img alt="" className="design-5" src={imgBatteryDark} />
                </div>
              </div>
              <div className="design-11" data-node-id="I179:6454;486:2249" data-name="Time / Dark">
                <div className="design-12" data-node-id="I179:6454;486:2250" data-name="Time / Dark (Background/Mask)">
                  <img alt="" className="design-5" src={imgTimeDarkBackgroundMask} />
                </div>
                <div className="design-13" data-node-id="I179:6454;486:2251" data-name="Time / Dark">
                  <div className="design-14" data-node-id="I179:6454;486:2252" data-name="9:41">
                    <img alt="" className="design-5" src={img941} />
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
      <div className="design-187" data-node-id="179:6455" data-name="Content">
        <div className="design-188" data-node-id="179:6456" data-name="Header">
          <p className="design-129" data-node-id="179:6457">
            돌봄 캘린더
          </p>
          <button type="button" className="calendar-header-today" onClick={() => app.selectDate(localDate())}>오늘</button>
        </div>
        <div className="design-191" data-node-id="220:5998" data-name="Scroll">
          <div className="design-192" data-node-id="220:5999" data-name="월간 캘린더">
            <div className="design-193" data-node-id="220:6000" data-name="월 이동">
              <div className="design-61" data-node-id="220:6001" data-name="icon/chevL">
                <img alt="" className="design-5" src={imgIconChevL} />
              </div>
              <p className="design-194" data-node-id="220:6003">
                2026년 10월
              </p>
              <div className="design-61" data-node-id="220:6004" data-name="icon/chevR">
                <img alt="" className="design-5" src={imgIconChevR} />
              </div>
            </div>
            <div className="design-195" data-node-id="220:6006" data-name="요일">
              <div className="design-196" data-node-id="220:6007" data-name="Frame">
                <p className="design-56" data-node-id="220:6008">
                  일
                </p>
              </div>
              <div className="design-196" data-node-id="220:6009" data-name="Frame">
                <p className="design-21" data-node-id="220:6010">
                  월
                </p>
              </div>
              <div className="design-196" data-node-id="220:6011" data-name="Frame">
                <p className="design-21" data-node-id="220:6012">
                  화
                </p>
              </div>
              <div className="design-196" data-node-id="220:6013" data-name="Frame">
                <p className="design-21" data-node-id="220:6014">
                  수
                </p>
              </div>
              <div className="design-196" data-node-id="220:6015" data-name="Frame">
                <p className="design-21" data-node-id="220:6016">
                  목
                </p>
              </div>
              <div className="design-196" data-node-id="220:6017" data-name="Frame">
                <p className="design-21" data-node-id="220:6018">
                  금
                </p>
              </div>
              <div className="design-196" data-node-id="220:6019" data-name="Frame">
                <p className="design-56" data-node-id="220:6020">
                  토
                </p>
              </div>
            </div>
            <div className="design-195" data-node-id="220:6021" data-name="Week 1">
              <div className="design-197" data-node-id="220:6022" data-name="Frame" />
              <div className="design-197" data-node-id="220:6023" data-name="Frame" />
              <div className="design-197" data-node-id="220:6024" data-name="Frame" />
              <div className="design-197" data-node-id="220:6025" data-name="Frame" />
              <div className="design-198" data-node-id="220:6026" data-name="Frame">
                <div className="design-199" data-node-id="220:6027" data-name="Frame">
                  <p className="design-190" data-node-id="220:6028">
                    1
                  </p>
                </div>
                <div className="design-200" data-node-id="220:6029" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame} />
                </div>
              </div>
              <div className="design-198" data-node-id="220:6031" data-name="Frame">
                <div className="design-199" data-node-id="220:6032" data-name="Frame">
                  <p className="design-190" data-node-id="220:6033">
                    2
                  </p>
                </div>
                <div className="design-200" data-node-id="220:6034" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame1} />
                </div>
              </div>
              <div className="design-198" data-node-id="220:6036" data-name="Frame">
                <div className="design-199" data-node-id="220:6037" data-name="Frame">
                  <p className="design-149" data-node-id="220:6038">
                    3
                  </p>
                </div>
                <div className="design-200" data-node-id="220:6039" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame} />
                </div>
              </div>
            </div>
            <div className="design-195" data-node-id="220:6041" data-name="Week 2">
              <div className="design-198" data-node-id="220:6042" data-name="Frame">
                <div className="design-199" data-node-id="220:6043" data-name="Frame">
                  <p className="design-149" data-node-id="220:6044">
                    4
                  </p>
                </div>
                <div className="design-200" data-node-id="220:6045" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame} />
                </div>
              </div>
              <div className="design-198" data-node-id="220:6047" data-name="Frame">
                <div className="design-199" data-node-id="220:6048" data-name="Frame">
                  <p className="design-190" data-node-id="220:6049">
                    5
                  </p>
                </div>
                <div className="design-200" data-node-id="220:6050" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame} />
                </div>
              </div>
              <div className="design-198" data-node-id="220:6052" data-name="Frame">
                <div className="design-199" data-node-id="220:6053" data-name="Frame">
                  <p className="design-190" data-node-id="220:6054">
                    6
                  </p>
                </div>
                <div className="design-200" data-node-id="220:6055" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame1} />
                </div>
              </div>
              <div className="design-198" data-node-id="220:6057" data-name="Frame">
                <div className="design-199" data-node-id="220:6058" data-name="Frame">
                  <p className="design-190" data-node-id="220:6059">
                    7
                  </p>
                </div>
                <div className="design-200" data-node-id="220:6060" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame} />
                </div>
              </div>
              <div className="design-198" data-node-id="220:6062" data-name="Frame">
                <div className="design-199" data-node-id="220:6063" data-name="Frame">
                  <p className="design-190" data-node-id="220:6064">
                    8
                  </p>
                </div>
                <div className="design-201" data-node-id="220:6065" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame2} />
                </div>
              </div>
              <div className="design-198" data-node-id="220:6068" data-name="Frame">
                <div className="design-199" data-node-id="220:6069" data-name="Frame">
                  <p className="design-190" data-node-id="220:6070">
                    9
                  </p>
                </div>
                <div className="design-200" data-node-id="220:6071" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame} />
                </div>
              </div>
              <div className="design-198" data-node-id="220:6073" data-name="Frame">
                <div className="design-199" data-node-id="220:6074" data-name="Frame">
                  <p className="design-149" data-node-id="220:6075">
                    10
                  </p>
                </div>
                <div className="design-200" data-node-id="220:6076" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame} />
                </div>
              </div>
            </div>
            <div className="design-195" data-node-id="220:6078" data-name="Week 3">
              <div className="design-198" data-node-id="220:6079" data-name="Frame">
                <div className="design-199" data-node-id="220:6080" data-name="Frame">
                  <p className="design-149" data-node-id="220:6081">
                    11
                  </p>
                </div>
                <div className="design-200" data-node-id="220:6082" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame1} />
                </div>
              </div>
              <div className="design-198" data-node-id="220:6084" data-name="Frame">
                <div className="design-199" data-node-id="220:6085" data-name="Frame">
                  <p className="design-190" data-node-id="220:6086">
                    12
                  </p>
                </div>
                <div className="design-200" data-node-id="220:6087" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame} />
                </div>
              </div>
              <div className="design-198" data-node-id="220:6089" data-name="Frame">
                <div className="design-199" data-node-id="220:6090" data-name="Frame">
                  <p className="design-190" data-node-id="220:6091">
                    13
                  </p>
                </div>
                <div className="design-200" data-node-id="220:6092" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame} />
                </div>
              </div>
              <div className="design-198" data-node-id="220:6094" data-name="Frame">
                <div className="design-199" data-node-id="220:6095" data-name="Frame">
                  <p className="design-190" data-node-id="220:6096">
                    14
                  </p>
                </div>
                <div className="design-200" data-node-id="220:6097" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame1} />
                </div>
              </div>
              <div className="design-198" data-node-id="220:6099" data-name="Frame">
                <div className="design-199" data-node-id="220:6100" data-name="Frame">
                  <p className="design-190" data-node-id="220:6101">
                    15
                  </p>
                </div>
                <div className="design-200" data-node-id="220:6102" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame} />
                </div>
              </div>
              <div className="design-198" data-node-id="220:6104" data-name="Frame">
                <div className="design-199" data-node-id="220:6105" data-name="Frame">
                  <p className="design-190" data-node-id="220:6106">
                    16
                  </p>
                </div>
                <div className="design-200" data-node-id="220:6107" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame} />
                </div>
              </div>
              <div className="design-198" data-node-id="220:6109" data-name="Frame">
                <div className="design-199" data-node-id="220:6110" data-name="Frame">
                  <p className="design-149" data-node-id="220:6111">
                    17
                  </p>
                </div>
                <div className="design-200" data-node-id="220:6112" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame} />
                </div>
              </div>
            </div>
            <div className="design-195" data-node-id="220:6114" data-name="Week 4">
              <div className="design-198" data-node-id="220:6115" data-name="Frame">
                <div className="design-202" data-node-id="220:6116" data-name="Frame">
                  <p className="design-73" data-node-id="220:6117">
                    18
                  </p>
                </div>
                <div className="design-203" data-node-id="220:6118" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame3} />
                </div>
              </div>
              <div className="design-198" data-node-id="220:6122" data-name="Frame">
                <div className="design-199" data-node-id="220:6123" data-name="Frame">
                  <p className="design-190" data-node-id="220:6124">
                    19
                  </p>
                </div>
                <div className="design-200" data-node-id="220:6125" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame} />
                </div>
              </div>
              <div className="design-198" data-node-id="220:6127" data-name="Frame">
                <div className="design-199" data-node-id="220:6128" data-name="Frame">
                  <p className="design-190" data-node-id="220:6129">
                    20
                  </p>
                </div>
                <div className="design-200" data-node-id="220:6130" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame} />
                </div>
              </div>
              <div className="design-198" data-node-id="220:6132" data-name="Frame">
                <div className="design-199" data-node-id="220:6133" data-name="Frame">
                  <p className="design-190" data-node-id="220:6134">
                    21
                  </p>
                </div>
                <div className="design-200" data-node-id="220:6135" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame1} />
                </div>
              </div>
              <div className="design-198" data-node-id="220:6137" data-name="Frame">
                <div className="design-199" data-node-id="220:6138" data-name="Frame">
                  <p className="design-190" data-node-id="220:6139">
                    22
                  </p>
                </div>
                <div className="design-200" data-node-id="220:6140" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame} />
                </div>
              </div>
              <div className="design-198" data-node-id="220:6142" data-name="Frame">
                <div className="design-199" data-node-id="220:6143" data-name="Frame">
                  <p className="design-190" data-node-id="220:6144">
                    23
                  </p>
                </div>
                <div className="design-200" data-node-id="220:6145" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame} />
                </div>
              </div>
              <div className="design-198" data-node-id="220:6147" data-name="Frame">
                <div className="design-199" data-node-id="220:6148" data-name="Frame">
                  <p className="design-149" data-node-id="220:6149">
                    24
                  </p>
                </div>
                <div className="design-200" data-node-id="220:6150" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame} />
                </div>
              </div>
            </div>
            <div className="design-195" data-node-id="220:6152" data-name="Week 5">
              <div className="design-198" data-node-id="220:6153" data-name="Frame">
                <div className="design-199" data-node-id="220:6154" data-name="Frame">
                  <p className="design-149" data-node-id="220:6155">
                    25
                  </p>
                </div>
                <div className="design-200" data-node-id="220:6156" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame1} />
                </div>
              </div>
              <div className="design-198" data-node-id="220:6158" data-name="Frame">
                <div className="design-199" data-node-id="220:6159" data-name="Frame">
                  <p className="design-190" data-node-id="220:6160">
                    26
                  </p>
                </div>
                <div className="design-200" data-node-id="220:6161" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame} />
                </div>
              </div>
              <div className="design-198" data-node-id="220:6163" data-name="Frame">
                <div className="design-199" data-node-id="220:6164" data-name="Frame">
                  <p className="design-190" data-node-id="220:6165">
                    27
                  </p>
                </div>
                <div className="design-200" data-node-id="220:6166" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame} />
                </div>
              </div>
              <div className="design-198" data-node-id="220:6168" data-name="Frame">
                <div className="design-199" data-node-id="220:6169" data-name="Frame">
                  <p className="design-190" data-node-id="220:6170">
                    28
                  </p>
                </div>
                <div className="design-200" data-node-id="220:6171" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame1} />
                </div>
              </div>
              <div className="design-198" data-node-id="220:6173" data-name="Frame">
                <div className="design-199" data-node-id="220:6174" data-name="Frame">
                  <p className="design-190" data-node-id="220:6175">
                    29
                  </p>
                </div>
                <div className="design-200" data-node-id="220:6176" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame} />
                </div>
              </div>
              <div className="design-198" data-node-id="220:6178" data-name="Frame">
                <div className="design-199" data-node-id="220:6179" data-name="Frame">
                  <p className="design-190" data-node-id="220:6180">
                    30
                  </p>
                </div>
                <div className="design-200" data-node-id="220:6181" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame} />
                </div>
              </div>
              <div className="design-198" data-node-id="220:6183" data-name="Frame">
                <div className="design-199" data-node-id="220:6184" data-name="Frame">
                  <p className="design-149" data-node-id="220:6185">
                    31
                  </p>
                </div>
                <div className="design-200" data-node-id="220:6186" data-name="Frame">
                  <img alt="" className="design-5" src={imgFrame} />
                </div>
              </div>
            </div>
          </div>
          <div className="design-204" data-node-id="220:6188" data-name="선택일 헤더">
            <p className="design-205" data-node-id="220:6189">
              10월 18일 일요일
            </p>
            <p className="design-206" data-node-id="220:6190">
              일정 3개
            </p>
          </div>
          <div className="design-207" data-node-id="220:6191" data-name="일정 목록">
            <div className="design-208" data-node-id="220:6192" data-name="Frame">
              <div className="design-209" data-node-id="220:6193" data-name="Frame">
                <div className="design-210 calendar-icon--medicine" data-node-id="220:6194" data-name="Frame">
                  <div className="design-61" data-node-id="220:6195" data-name="pill">
                    <img alt="" className="design-5" src={imgPill} />
                  </div>
                </div>
                <div className="design-211" data-node-id="220:6197" data-name="Frame">
                  <p className="design-212" data-node-id="220:6198">
                    아침 약 복용
                  </p>
                  <p className="design-213" data-node-id="220:6199">
                    오전 8:00 · 완료
                  </p>
                </div>
                <div className="design-214" data-node-id="220:6200" data-name="Frame">
                  <div className="design-145" data-node-id="220:6201" data-name="check">
                    <img alt="" className="design-5" src={imgCheck} />
                  </div>
                </div>
              </div>
            </div>
            <div className="design-208" data-node-id="220:6203" data-name="Frame">
              <div className="design-209" data-node-id="220:6204" data-name="Frame">
                <div className="design-210 calendar-icon--hospital" data-node-id="220:6205" data-name="Frame">
                  <div className="design-61" data-node-id="220:6206" data-name="plus">
                    <img alt="" className="design-5" src={imgPlus} />
                  </div>
                </div>
                <div className="design-211" data-node-id="220:6208" data-name="Frame">
                  <p className="design-212" data-node-id="220:6209">
                    병원가기
                  </p>
                  <p className="design-213" data-node-id="220:6210">
                    오후 1:00 · 예정
                  </p>
                </div>
                <div className="design-215" data-node-id="220:6211" data-name="Frame">
                  <div className="design-145" data-node-id="220:6212" data-name="check">
                    <img alt="" className="design-5" src={imgCheck1} />
                  </div>
                </div>
              </div>
            </div>
            <div className="design-208" data-node-id="220:6458" data-name="Frame">
              <div className="design-209" data-node-id="220:6459" data-name="Frame">
                <div className="design-210" data-node-id="220:6460" data-name="Frame">
                  <div className="design-77" data-node-id="220:6461" data-name="icon/users">
                    <div className="design-216" data-node-id="220:6462" data-name="Group">
                      <div className="design-217">
                        <img alt="" className="design-28" src={imgGroup} />
                      </div>
                    </div>
                  </div>
                </div>
                <div className="design-211" data-node-id="220:6466" data-name="Frame">
                  <p className="design-212" data-node-id="220:6467">
                    가족 모임
                  </p>
                  <p className="design-213" data-node-id="220:6468">
                    오후 7:00 · 예정
                  </p>
                </div>
                <div className="design-215" data-node-id="220:6469" data-name="Frame">
                  <div className="design-145" data-node-id="220:6470" data-name="check">
                    <img alt="" className="design-5" src={imgCheck1} />
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>
        <a className="design-218" data-node-id="179:6464" data-name="일정 추가 FAB">
          <div className="design-61" data-node-id="179:6465" data-name="icon/plus">
            <img alt="" className="design-5" src={imgIconPlus} />
          </div>
          <p className="design-136" data-node-id="179:6467">
            일정 추가
          </p>
        </a>
        <a className="design-219" data-node-id="179:6664" data-name="말로 추가">
          <div className="design-220" data-node-id="179:6665" data-name="icon/mic">
            <div className="design-118" data-node-id="179:6666" data-name="Group">
              <div className="design-221">
                <img alt="" className="design-28" src={imgGroup1} />
              </div>
            </div>
          </div>
        </a>
      </div>
      <div className="design-75" data-node-id="179:6670" data-name="TabBar (앱 화면)">
        <div className="design-76" data-node-id="I179:6670;13:956" data-name="tab/home">
          <div className="design-77" data-node-id="I179:6670;13:957" data-name="icon/home">
            <div className="design-78" data-node-id="I179:6670;13:958" data-name="Group">
              <div className="design-79">
                <img alt="" className="design-28" src={imgGroup2} />
              </div>
            </div>
          </div>
          <p className="design-21" data-node-id="I179:6670;13:960">
            홈
          </p>
        </div>
        <div className="design-76" data-node-id="I179:6670;13:961" data-name="tab/calendar">
          <div className="design-77" data-node-id="I179:6670;13:962" data-name="icon/calendar">
            <div className="design-80" data-node-id="I179:6670;13:963" data-name="Group">
              <div className="design-81">
                <img alt="" className="design-28" src={imgGroup3} />
              </div>
            </div>
          </div>
          <p className="design-56" data-node-id="I179:6670;13:966">
            캘린더
          </p>
        </div>
        <div className="design-76" data-node-id="I179:6670;13:967" data-name="tab/chat">
          <div className="design-77" data-node-id="I179:6670;13:968" data-name="icon/chat">
            <div className="design-82" data-node-id="I179:6670;13:969" data-name="Group">
              <div className="design-83">
                <img alt="" className="design-28" src={imgGroup4} />
              </div>
            </div>
          </div>
          <p className="design-21" data-node-id="I179:6670;13:971">
            대화
          </p>
        </div>
        <div className="design-76" data-node-id="I179:6670;13:972" data-name="tab/community">
          <div className="design-77" data-node-id="I179:6670;13:973" data-name="icon/community">
            <div className="design-84" data-node-id="I179:6670;13:974" data-name="Group">
              <div className="design-85">
                <img alt="" className="design-28" src={imgGroup5} />
              </div>
            </div>
          </div>
          <p className="design-21" data-node-id="I179:6670;13:977">
            커뮤니티
          </p>
        </div>
        <div className="design-76" data-node-id="I179:6670;13:978" data-name="tab/settings">
          <div className="design-77" data-node-id="I179:6670;13:979" data-name="icon/settings">
            <div className="design-86" data-node-id="I179:6670;13:980" data-name="Group">
              <div className="design-87">
                <img alt="" className="design-28" src={imgGroup6} />
              </div>
            </div>
          </div>
          <p className="design-21" data-node-id="I179:6670;13:983">
            내 설정
          </p>
        </div>
      </div>
    </div>;
}
