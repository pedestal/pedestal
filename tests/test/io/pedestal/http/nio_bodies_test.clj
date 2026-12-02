; Copyright 2026 Nubank NA

; The use and distribution terms for this software are covered by the
; Eclipse Public License 1.0 (http://opensource.org/licenses/eclipse-1.0)
; which can be found in the file epl-v10.html at the root of this distribution.
;
; By using this software in any fashion, you are agreeing to be bound by
; the terms of this license.
;
; You must not remove this notice, or any other, from this software.

(ns io.pedestal.http.nio-bodies-test
  "NIO response bodies (ByteBuffer, ReadableByteChannel) in any servlet container: through a servlet response
  class that Pedestal doesn't know (io.pedestal.test's mock response, wrapped), and through a real Jetty
  connector, which keeps its own implementation."
  (:require [clj-http.client :as http]
            [clojure.test :refer [deftest is]]
            [io.pedestal.connector :as conn]
            [io.pedestal.http.impl.servlet-interceptor :as si]
            [io.pedestal.http.jetty :as jetty]
            [io.pedestal.interceptor :refer [interceptor]]
            [io.pedestal.internal :as i]
            [io.pedestal.test :as servlet-test])
  (:import (jakarta.servlet.http HttpServletResponseWrapper)
           (java.io ByteArrayInputStream)
           (java.net ServerSocket)
           (java.nio ByteBuffer)
           (java.nio.channels Channels ReadableByteChannel)))

(def ^:private port
  "A free port, so that this test doesn't depend on a port that another test or process uses."
  (with-open [socket (ServerSocket. 0)]
    (.getLocalPort socket)))

(def ^:private large-size
  "Larger than the response buffer of the mock (1500 bytes) and of Jetty (32 KiB)."
  100000)

(def ^:private large-body (apply str (repeat large-size "x")))

(def ^:private *closed-channels (atom 0))

(defn ^:private tracking-channel
  "Wraps a channel to count how many times it is closed."
  ^ReadableByteChannel [^ReadableByteChannel channel]
  (reify ReadableByteChannel
    (read [_ buffer] (.read channel buffer))
    (isOpen [_] (.isOpen channel))
    (close [_]
      (swap! *closed-channels inc)
      (.close channel))))

(def ^:private bodies
  {"/byte-buffer"  #(ByteBuffer/wrap (.getBytes "Hello ByteBuffer" "UTF-8"))
   "/byte-channel" #(tracking-channel (Channels/newChannel (ByteArrayInputStream. (.getBytes ^String large-body "UTF-8"))))})

(def ^:private handler
  (interceptor
    {:name  ::handler
     :enter (fn [context]
              (let [body-fn (get bodies (get-in context [:request :uri]))]
                (assoc context :response {:status  200
                                          :headers {"Content-Type" "text/plain"}
                                          :body    (body-fn)})))}))

(defn ^:private mock-get
  "A request through io.pedestal.test's mock servlet objects, with the response wrapped in an
  HttpServletResponseWrapper: io.pedestal.test extends the NIO protocol to its own mock response, and
  the wrapper stands for a servlet container's response class, which Pedestal doesn't know."
  [path]
  (let [service-fn (si/http-interceptor-service-fn [handler])
        wrapped    (fn [servlet request response]
                     (service-fn servlet request (HttpServletResponseWrapper. response)))]
    (i/with-deprecations-suppressed
      (servlet-test/response-for wrapped :get path :timeout 5000))))

(defmacro ^:private with-jetty
  [& body]
  `(let [connector# (jetty/create-connector (-> (conn/default-connector-map port)
                                                (conn/with-interceptors [handler]))
                                            nil)]
     (try
       (conn/start! connector#)
       ~@body
       (finally
         (conn/stop! connector#)))))

(defn ^:private jetty-get
  [path]
  (http/get (str "http://localhost:" port path) {:throw-exceptions false}))

(defn ^:private await-closed-channel
  "Waits (up to 2 seconds) for a tracked channel to be closed, which may happen after the client
  has received the response; returns true if it was."
  []
  (loop [remaining 100]
    (cond
      (pos? @*closed-channels) true
      (zero? remaining) false
      :else (do
              (Thread/sleep 20)
              (recur (dec remaining))))))

(deftest nio-bodies-through-a-servlet-response-that-is-not-jetty
  (let [response (mock-get "/byte-buffer")]
    (is (= 200 (:status response)))
    (is (= "text/plain" (get-in response [:headers "Content-Type"])))
    (is (= "Hello ByteBuffer" (:body response))))
  (reset! *closed-channels 0)
  (let [response (mock-get "/byte-channel")]
    (is (= 200 (:status response)))
    (is (= large-body (:body response))))
  (is (= 1 @*closed-channels) "the channel is closed once written"))

(deftest nio-bodies-through-jetty
  ;; Embedded Jetty keeps its own implementation, which sends the body without copying it.
  (with-jetty
    (let [response (jetty-get "/byte-buffer")]
      (is (= 200 (:status response)))
      (is (= "Hello ByteBuffer" (:body response))))
    (reset! *closed-channels 0)
    (let [response (jetty-get "/byte-channel")]
      (is (= 200 (:status response)))
      (is (= large-body (:body response))))
    ;; Closed by Jetty and by Pedestal's callback, possibly after the client has the body.
    (is (await-closed-channel) "the channel is closed")))
